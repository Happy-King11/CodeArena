"""Only against the isolated suite. Simulate a consumer disappearing before ACK."""
import os, subprocess, time
from smoke import client, user, login, call, poll, BASE

assert os.getenv("CODEARENA_ISOLATED")=="yes" and BASE=="http://127.0.0.1:18101/api"

def redis(commands):
    return subprocess.check_output(["redis-cli","-p","16388","-n","1","--raw"],
                                   input=commands+"\n",text=True).strip()

def query(sql):
    return subprocess.check_output(["mysql","--no-defaults","-h127.0.0.1","-P13308","-uroot","-N","codearena","-e",sql],text=True).strip()

a,admin=client(),client()
uid=user(a)
login(admin,os.environ["CODEARENA_ADMIN_ACCOUNT"],os.environ["CODEARENA_ADMIN_PASSWORD"])
assert call(a,"/mall/point/sign")
product=call(admin,"/mall/product/add",dict(name="recovery",price=1,categoryId=1,stock=5))
call(a,"/mall/order/add",dict(productId=product,quantity=2,requestId="rollback"),fail=True)
assert query(f"SELECT stock FROM mall_product WHERE id={product}")=="5"
assert call(a,"/mall/point/balance",get=True)==1
now=int(time.time()*1000)
sale=call(admin,"/mall/seckill/add",dict(startAt=now-60000,endAt=now+90000,productId=product,price=1,stock=2))
call(admin,f"/mall/seckill/warm?id={sale}")
key=f"codearena:seckill:{{{sale}}}:"
keys=" ".join(key+k for k in ["stock","users","config","orders","stream"])
rid=now
result=redis(f"""MULTI
FCALL codearena_seckill_reserve_v1 5 {keys} {uid} {rid}
XREADGROUP GROUP codearena-orders interrupted COUNT 1 STREAMS {key}stream >
EXEC""")
assert "QUEUED" in result and str(rid) in result,result
poll(lambda:call(a,f"/mall/seckill/result?activityId={sale}&id={rid}",get=True),lambda r:r["status"]=="SUCCESS",35)
redis(f"XADD {key}stream * id {rid} uid {uid}")
poll(lambda:redis(f"XLEN {key}stream"),lambda size:size=="0",15)
assert query(f"SELECT COUNT(*) FROM mall_order WHERE activityId={sale}")=="1"
assert query(f"SELECT COUNT(*) FROM point_record WHERE userId={uid} AND bizType='EXCHANGE'")=="1"
assert call(a,"/mall/point/balance",get=True)==0
assert redis(f"XPENDING {key}stream codearena-orders").splitlines()[0]=="0"
print("stock rollback, abandoned delivery and duplicate settlement passed")
