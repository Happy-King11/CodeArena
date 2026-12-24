"""Isolated integration test. Requires fixtures 101, 201 and a sandbox contract stub."""
import json, os, time, uuid, http.cookiejar, urllib.request, urllib.error

BASE = os.environ.get("CODEARENA_URL", "http://127.0.0.1:18101/api")
password = uuid.uuid4().hex
def client():
    return urllib.request.build_opener(urllib.request.ProxyHandler({}),
        urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

def call(c, url, data=None, get=False, fail=False):
    req = urllib.request.Request(BASE + url, None if get else json.dumps(data or {}).encode(),
        {"Content-Type":"application/json"})
    try:
        with c.open(req, timeout=60) as r:
            result=json.load(r)
    except urllib.error.HTTPError as e:
        raise AssertionError((url, e.code, e.read()[:250]))
    assert (result["code"] != 0) == fail, (url,result)
    return result.get("data")

def login(c, name, pwd):
    return call(c,"/user/login",dict(userAccount=name,userPassword=pwd))["id"]

def user(c):
    name = "ca" + uuid.uuid4().hex[:14]
    uid = call(c,"/user/register",dict(userAccount=name,userPassword=password,checkPassword=password))
    assert str(login(c,name,password)) == str(uid)
    return uid

def poll(action, predicate, timeout=65):
    end = time.time()+timeout
    while time.time() < end:
        value=action()
        if predicate(value):
            return value
        time.sleep(1)
    raise AssertionError(value)

def run():
    a,b,admin=client(),client(),client()
    uid=user(a)
    other=user(b)
    login(admin,os.environ["CODEARENA_ADMIN_ACCOUNT"],os.environ["CODEARENA_ADMIN_PASSWORD"])
    print("login passed",flush=True)
    for action in ("add","edit","update","delete"):
        call(a,"/question/"+action,dict(id=101,title="denied",content="test",tags=["math"]),fail=True)
    call(a,"/mall/product/admin/list",{},fail=True)
    product=call(admin,"/mall/product/add",dict(name="hidden",categoryId=1,price=1,stock=1,physical=False))
    call(admin,f"/mall/product/update?id={product}&onSale=false&restock=0")
    query=dict(onSale=False,name="hidden")
    assert call(admin,"/mall/product/admin/list",query)["records"][0]["id"]==product
    assert not call(a,"/mall/product/list/page",query)["records"]
    call(admin,f"/mall/product/update?id={product}&onSale=true&restock=0")
    assert call(a,"/mall/product/list/page",query)["records"]
    call(a,"/mall/product/add",{},fail=True)
    call(client(),"/mall/point/sign",fail=True)
    assert call(a,"/mall/point/sign")
    assert not call(a,"/mall/point/sign")
    assert call(a,"/mall/point/streak",get=True)==1
    assert str(call(a,"/question/daily/get",get=True)["id"])=="101"
    assert call(a,"/question/list/page/vo",{"pageSize":1})["total"]>=2
    print("session, role, pagination and sign passed",flush=True)
    for code, expected in [("bad","Wrong Answer"),("sum","Accepted"),("sum","Accepted")]:
        sid=call(a,"/question/question_submit/do",dict(questionId=101,language="java",code=code))
        def records():
            return call(a,"/question/question_submit/list/page",dict(userId=uid,questionId=101))["records"]
        result=poll(records, lambda rows:any(str(r["id"])==str(sid) and r["status"]>=2 for r in rows))
        assert next(r for r in result if str(r["id"])==str(sid))["judgeInfo"]["message"]==expected, result
    balance=lambda:call(a,"/mall/point/balance",get=True)
    poll(balance,lambda v:v==11)
    print("judge contract and reward passed",flush=True)
    call(a,"/mall/cart/update?productId=201&quantity=2")
    req=dict(fromCart=True,requestId="test1")
    oid=call(a,"/mall/order/add",req)
    call(a,f"/mall/order/admin/detail?id={oid}",get=True,fail=True)
    call(b,f"/mall/order/detail?id={oid}",get=True,fail=True)
    summary=call(admin,f"/mall/order/admin/detail?id={oid}",get=True)
    assert summary["order"]["id"]==oid and summary["items"][0]["quantity"]==2
    assert call(a,"/mall/order/add",req)==oid and balance()==1
    call(b,f"/mall/order/cancel?id={oid}",fail=True)
    call(a,f"/mall/order/cancel?id={oid}")
    call(a,f"/mall/order/cancel?id={oid}",fail=True)
    assert balance()==11
    call(a,"/mall/cart/update?productId=201&quantity=1")
    call(a,f"/mall/cart/update?productId={product}&quantity=1")
    batch=call(a,"/mall/order/add",dict(fromCart=True,requestId="mixed-basket"))
    lines=call(admin,f"/mall/order/admin/detail?id={batch}",get=True)["items"]
    assert {line["productId"] for line in lines}=={201,product}
    assert balance()==5
    call(a,f"/mall/order/cancel?id={batch}")
    assert balance()==11
    print("exchange and refund passed",flush=True)
    call(b,f"/user/follow/do?followId={uid}&active=true")
    post=call(a,"/forum/post/add",dict(title="demo",content="review",questionId=101))
    call(b,f"/forum/post/get?id={post}",get=True,fail=True)
    call(admin,f"/forum/post/review?id={post}&visible=true&featured=true")
    feed=call(b,"/forum/feed/list",get=True)
    assert str(feed["records"][0]["id"])==str(post),feed
    cid=call(b,"/forum/comment/add",dict(postId=post,content="hello"))
    call(a,"/forum/comment/add",dict(postId=post,parentId=cid,content="thanks"))
    call(b,f"/forum/thumb/do?id={post}&active=true")
    assert call(b,f"/forum/thumb/list?id={post}&comment=false",get=True)["liked"]
    poll(balance, lambda v:v==31)
    print("follow, review, feed, replies and award passed",flush=True)
    start=int(time.time()*1000)
    sale=call(admin,"/mall/seckill/add",dict(startAt=start-60000,endAt=start+120000,productId=201,price=1,stock=2))
    call(admin,f"/mall/seckill/warm?id={sale}")
    reserve=f"/mall/seckill/do?activityId={sale}"
    for who,expected in [(b,"FAILED"),(a,"SUCCESS")]:
        rid=call(who,reserve)
        poll(lambda:call(who,f"/mall/seckill/result?activityId={sale}&id={rid}",get=True),lambda v:v["status"]==expected)
    assert call(a,reserve)==rid and balance()==30
    print("seckill compensation, retry and order passed",flush=True)

if __name__=="__main__":
    run()
