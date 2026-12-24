"""Local only. Creates 1000 disposable users in the isolated MySQL fixture."""
import http.client, json
import concurrent.futures, threading, time, os, subprocess, statistics, uuid
from smoke import client, call, login, BASE, poll, password

assert BASE=="http://127.0.0.1:18101/api" and os.getenv("CODEARENA_ISOLATED")=="yes"

def sql(stmt):
    return subprocess.check_output(["mysql","--no-defaults","-h127.0.0.1","-P13308","-uroot","-N","codearena","-e",stmt],text=True).strip()

admin=client()
login(admin,os.environ["CODEARENA_ADMIN_ACCOUNT"],os.environ["CODEARENA_ADMIN_PASSWORD"])
base="load"+uuid.uuid4().hex[:9]
call(admin,"/user/register",dict(userAccount=base,userPassword=password,checkPassword=password))
start=int(time.time()*1000)
sql(f"""INSERT INTO user (id,userAccount,userPassword)
WITH RECURSIVE nums AS (SELECT 0 AS i UNION ALL SELECT i+1 FROM nums WHERE i<999)
SELECT {start}+i,concat('{base}',i),userPassword FROM nums JOIN user ON userAccount='{base}';
INSERT INTO point_account(userId,balance) SELECT id,10 FROM user WHERE id BETWEEN {start} AND {start+999}""")
def setup(i):
    c=client()
    login(c,base+str(i),password)
    return c
with concurrent.futures.ThreadPoolExecutor(12) as pool:
    clients=list(pool.map(setup,range(1000)))
print("1000 sessions ready", flush=True)
product=call(admin,"/mall/product/add",dict(name="stress",price=1,categoryId=1,stock=100))
now=int(time.time()*1000)
sale=call(admin,"/mall/seckill/add",dict(startAt=now-60000,endAt=now+300000,productId=product,price=1,stock=100))
call(admin,f"/mall/seckill/warm?id={sale}")
# 先建立 TCP 连接，将连接建立时间与请求处理时间分开统计。
def connect(c):
    conn=http.client.HTTPConnection("127.0.0.1",18101,timeout=60)
    conn.connect()
    jar=next(h.cookiejar for h in c.handlers if hasattr(h,"cookiejar"))
    return conn, "; ".join(cookie.name+"="+cookie.value for cookie in jar)
with concurrent.futures.ThreadPoolExecutor(16) as pool:
    connections=list(pool.map(connect,clients))
gate=threading.Barrier(1001,timeout=60)
def request(pair):
    conn,cookie=pair
    gate.wait()
    t=time.monotonic()
    try:
        conn.request("POST",f"/api/mall/seckill/do?activityId={sale}",b"{}",{"Content-Type":"application/json","Cookie":cookie})
        response=conn.getresponse()
        result=json.loads(response.read())
        if result.get("code")==0:
            status="accepted"
        elif result.get("message")=="SOLD_OUT":
            status="sold"
        else:
            status=str((response.status,result.get("message")))[:120]
    except Exception as e:
        status=str(e)[:100]
    finally:
        conn.close()
    return status,time.monotonic()-t
with concurrent.futures.ThreadPoolExecutor(1000) as pool:
    jobs=[pool.submit(request,c) for c in connections]
    t=time.monotonic()
    gate.wait()
    responses=[j.result() for j in jobs]
    elapsed=time.monotonic()-t
from collections import Counter
counts=Counter(x for x,_ in responses)
latency=sorted(x for _,x in responses)
print(sale,counts, "seconds",elapsed,"RPS",1000/elapsed,"P50/P95/P99",latency[499],latency[949],latency[989],flush=True)
def verify():
    return sql(f"""SELECT count(*),count(distinct userId), (select stock from mall_seckill where id={sale}),
    (select min(balance) from point_account where userId between {start} and {start+999}),
    (select sum(balance) from point_account where userId between {start} and {start+999}) FROM mall_order WHERE activityId={sale}""")
print(poll(verify,lambda s:s=="100\t100\t0\t9\t9900",90))
key=f"codearena:seckill:{{{sale}}}:stream"
def pending():
    # Passing the hash tag on stdin avoids brace expansion by Windows Redis CLI builds.
    return subprocess.check_output(["redis-cli","-p","16388","-n","1","--raw"],
        input=f"XPENDING {key} codearena-orders\n",text=True).splitlines()[0]
assert poll(pending,lambda v:v=="0")=="0"
print("XPENDING 0")
assert counts=={"accepted":100,"sold":900}
