"""Physical fulfillment, permissions and a WebSocket delivery check on local test fixtures."""
import base64, os, socket, time
from smoke import BASE, client, login, user, call, poll
assert BASE=="http://127.0.0.1:18101/api"
admin,a=client(),client()
login(admin,os.environ["CODEARENA_ADMIN_ACCOUNT"],os.environ["CODEARENA_ADMIN_PASSWORD"])
uid=user(a)
call(a,"/mall/point/sign")
address=call(a,"/mall/address/add",dict(contact="test",phone="123",address="test"))
product=call(admin,"/mall/product/add",dict(name="book",price=1,categoryId=2,stock=5,physical=True))
call(a,"/mall/order/add",dict(productId=product,requestId="no-address"),fail=True)
order=call(a,"/mall/order/add",dict(productId=product,addressId=address,requestId="book"))
assert call(admin,f"/mall/order/process?id={order}")
assert call(admin,f"/mall/order/process?id={order}&tracking=TEST")
call(a,f"/mall/order/cancel?id={order}",fail=True)
assert call(a,f"/mall/order/complete?id={order}")
assert call(a,"/mall/point/balance",get=True)==0
assert call(admin,"/user/stats/uv",get=True)>0
print("address, shipping, confirmation and UV passed",flush=True)
jar=next(h.cookiejar for h in a.handlers if hasattr(h,"cookiejar"))
cookie="; ".join(c.name+"="+c.value for c in jar)
key=base64.b64encode(os.urandom(16)).decode()
with socket.create_connection(("127.0.0.1",18101),timeout=20) as ws:
    ws.sendall(("GET /api/user/ws HTTP/1.1\r\nHost: 127.0.0.1:18101\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                f"Sec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\nCookie: {cookie}\r\n\r\n").encode())
    response=ws.recv(4096)
    assert b" 101 " in response,response[:160]
    time.sleep(2)  # wait for the gateway to finish the upstream WebSocket handshake
    post=call(a,"/forum/post/add",dict(title="ws-test",content="test"))
    call(admin,"/forum/comment/add",dict(postId=post,content="ok"))
    data=b""
    while str(post).encode() not in data:
        frame=ws.recv(1024)
        assert frame, "socket closed"
        data+=frame
    print("websocket notification passed")
