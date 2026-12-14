"""Exercise a unique fixture on the isolated Redis server."""
import subprocess
import uuid

prefix = 'codearena:seckill:{test-' + uuid.uuid4().hex + '}:'
keys = [prefix+k for k in ['stock','users','config','orders','stream']]

def cmd(*args):
    return subprocess.check_output(['redis-cli','-p','16388','-n','1','--raw',*map(str,args)],text=True).strip()

def call(action, user, order):
    return cmd('FCALL','codearena_seckill_'+action+'_v1',5,*keys,user,order)

try:
    assert call('reserve',10,11)=='UNAVAILABLE'
    cmd('SET',keys[0],1)
    cmd('HSET',keys[2],'state','ACTIVE','startAt',0,'endAt',9999999999999)
    cmd('XGROUP','CREATE',keys[4],'test','0','MKSTREAM')
    assert call('reserve',10,11)=='11'
    assert call('reserve',10,12)=='11'
    assert call('reserve',20,21)=='SOLD_OUT'
    assert call('cancel',20,11)=='CONFLICT'
    assert call('cancel',10,11)=='OK'
    assert call('cancel',10,11)=='OK'
    assert cmd('GET',keys[0])=='1'
    assert call('reserve',10,13)=='13'
    assert call('confirm',10,13)=='OK'
    assert call('confirm',10,13)=='OK'
    assert call('cancel',10,13)=='CONFLICT'
    assert cmd('GET',keys[0])=='0'
    assert cmd('XLEN',keys[4])=='2'
    print('Redis Functions tests passed')
finally:
    cmd('DEL',*keys)
