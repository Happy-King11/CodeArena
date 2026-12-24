"""Windows integration harness. Start Nacos and build jars before running."""
from pathlib import Path
import os, subprocess as sp, time, secrets, sys, tempfile, socket
import urllib.request
from http.server import ThreadingHTTPServer,BaseHTTPRequestHandler
import json,threading

class Stub(BaseHTTPRequestHandler):
 def do_POST(self):
  req=json.loads(self.rfile.read(int(self.headers['content-length'])))
  body=json.dumps(dict(status=2,judgeInfo=dict(memory=5,time=5),outputList=[str(sum(map(int,x.split()))) if req["code"]=="sum" else "x" for x in req["inputList"]])).encode()
  self.send_response(200);self.send_header('Content-Length',str(len(body)));self.end_headers();self.wfile.write(body)

root=Path(__file__).resolve().parents[1]
frontend=root.parent/"frontend"
os.chdir(root)
env=os.environ.copy()
env.update(SPRING_DATASOURCE_URL="jdbc:mysql://127.0.0.1:13308/codearena?allowPublicKeyRetrieval=true&useSSL=false",
           SPRING_DATASOURCE_USERNAME="root", SPRING_DATASOURCE_PASSWORD="",
           SPRING_REDIS_HOST="127.0.0.1",SPRING_REDIS_PORT="16388",SPRING_REDIS_DATABASE="1",
           SPRING_CLOUD_NACOS_DISCOVERY_IP="127.0.0.1",SPRING_CLOUD_NACOS_DISCOVERY_GROUP="CODEARENA_TEST_"+secrets.token_hex(4),
           SPRING_CLOUD_NACOS_DISCOVERY_SERVER_ADDR="127.0.0.1:8848",
           SERVER_ADDRESS="127.0.0.1",CODEARENA_ADMIN_ACCOUNT="testadmin",CODEARENA_ADMIN_PASSWORD=secrets.token_hex(12),
           SANDBOX_URL="http://127.0.0.1:18090/executeCode", CODEARENA_ISOLATED="yes",
           CODEARENA_URL="http://127.0.0.1:18101/api")
env.pop("SPRING_REDIS_PASSWORD",None)
env.pop("REDISCLI_AUTH",None)
if "--web" in sys.argv:
    env["CODEARENA_ORIGIN"]="http://127.0.0.1:5174"
preview = "--preview" in sys.argv
if preview:
    if "--web" in sys.argv or "--load" in sys.argv:
        raise SystemExit("Run --preview separately from regression tests.")
    env["CODEARENA_ORIGIN"]="http://127.0.0.1:5175"

def run(cmd, **kwargs):
    return sp.run(cmd,check=True,env=env,**kwargs)

def wait_port(port, proc):
    for _ in range(150):
        if proc.poll() is not None:
            raise RuntimeError(f"server failed on {port}")
        try:
            with socket.create_connection(("127.0.0.1",port),1):
                return
        except OSError:
            time.sleep(1)
    raise TimeoutError(port)

def launch(cmd,name,wd=root):
    with open(root/"target"/(name+".log"),"w") as log:
        p=sp.Popen(cmd,stdout=log,stderr=sp.STDOUT,env=env,cwd=wd,creationflags=sp.CREATE_NO_WINDOW)
    procs.append(p)
    return p

for port in [13308,16388,18090,*range(18101,18107)]:
    with socket.socket() as sock:
        sock.bind(("127.0.0.1",port))
(root/"target").mkdir(exist_ok=True)
srv=ThreadingHTTPServer(("127.0.0.1",18090),Stub)
threading.Thread(target=srv.serve_forever,daemon=True).start()
procs=[]
mysql=None
redis=None
with tempfile.TemporaryDirectory(dir=root/"target") as tmp:
    try:
        data=Path(tmp)/"mysql"
        run(["mysqld","--no-defaults","--initialize-insecure","--datadir="+str(data)])
        mysql=launch(["mysqld","--no-defaults","--datadir="+str(data),"--mysqlx=OFF","--bind-address=127.0.0.1","--port=13308","--console"],"test-mysql")
        redis=launch(["redis-server","--bind","127.0.0.1","--port","16388","--appendonly","no"],"test-redis",tmp)
        wait_port(13308,mysql)
        wait_port(16388,redis)
        for script in ["create_table","index","init_data"]:
            run(["mysql","--no-defaults","-h127.0.0.1","-P13308","-uroot","--default-character-set=utf8mb4",
                 "-e",f"source sql/{script}.sql"])
        run(["redis-cli","-p","16388","-x","FUNCTION","LOAD","REPLACE"],
            input=Path("deploy/redis/functions/codearena_seckill_v1.lua").read_bytes())
        run([sys.executable,"tests/redis_functions.py"])
        servers=[]
        for i,n in enumerate(["gateway","user","question","judge","mall","forum"]):
            m="codearena-backend-"+n+("" if not i else "-service")
            jar=Path(m)/"target"/(m+"-0.0.1-SNAPSHOT.jar")
            servers.append(launch(["java","-XX:ActiveProcessorCount=2","-Xms64m","-Xmx240m","-Xss512k",
                 "-Dfile.encoding=UTF-8","-Duser.timezone=Asia/Shanghai","-jar",str(jar),"--server.port="+str(18101+i)],n))
        for i,s in enumerate(servers):
            wait_port(18101+i,s)
        for _ in range(60):
            try:
                if json.load(urllib.request.urlopen(env["CODEARENA_URL"]+"/question/daily/get",timeout=5))["code"]==0:
                    break
            except Exception:
                pass
            time.sleep(2)
        time.sleep(5)
        if preview:
            # Local demo only. Its database and generated credentials live in the
            # temporary directory and are removed together on normal shutdown.
            login=Path(tmp)/"preview-login.txt"
            login.write_text("Admin: testadmin\nPassword: "+env["CODEARENA_ADMIN_PASSWORD"]+"\n",encoding="utf-8")
            env.update(CODEARENA_PROXY="http://127.0.0.1:18101", VITE_STUB_JUDGE="true")
            web=launch(["node","node_modules/vite/bin/vite.js","--host","127.0.0.1",
                        "--port","5175","--strictPort"],"preview-web",frontend)
            wait_port(5175,web)
            print("Preview: http://127.0.0.1:5175 (temporary data, simulated judge)",flush=True)
            print("Local administrator login:", login,flush=True)
            print("Ctrl+C or create a file named STOP in",tmp,"to stop.",flush=True)
            try:
                while web.poll() is None and not (Path(tmp)/"STOP").exists():
                    time.sleep(1)
            except KeyboardInterrupt:
                pass
        else:
            run([sys.executable,"tests/smoke.py"])
            run([sys.executable,"tests/recovery.py"])
            run([sys.executable,"tests/fulfillment.py"])
        if "--web" in sys.argv:
            # Only pass the ephemeral test credentials to the local test runner.
            run(["node", "node_modules/@playwright/test/cli.js", "test"], cwd=frontend)
        if "--load" in sys.argv:
            run([sys.executable,"tests/load.py"])
    finally:
        for p in reversed(procs):
            if p.poll() is None:
                if p is mysql:
                    run(["mysqladmin","--no-defaults","-h127.0.0.1","-P13308","-uroot","shutdown"])
                elif p is redis:
                    run(["redis-cli","-p","16388","shutdown","nosave"])
                else:
                    p.terminate()
                p.wait(timeout=30)
        srv.shutdown()
