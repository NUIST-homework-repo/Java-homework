"""管理本任务已配置的独立MySQL实例，不安装软件、不操作其他项目的数据目录。"""
from pathlib import Path
import json,subprocess,sys,time
TASK=Path(__file__).resolve().parent.parent
BASE=TASK/'data/mysql-local'
def main():
    if len(sys.argv)!=2 or sys.argv[1] not in ('start','stop','status'):
        raise SystemExit('用法：python3 tools/mysql-local.py start|stop|status')
    if not (BASE/'instance.json').is_file() or not (BASE/'initialized').is_file():
        raise SystemExit('本机实例尚未配置。可自行安装MySQL并按README配置，不会自动创建或覆盖数据库。')
    info=json.loads((BASE/'instance.json').read_text()); binary=Path(info['basedir'])/'bin'
    options='--defaults-extra-file='+str(BASE/'root.cnf')
    def owned():
        result=subprocess.run([str(binary/'mysql'),options,'--batch','--skip-column-names','-e','SELECT @@datadir'],capture_output=True,text=True)
        return result.returncode==0 and Path(result.stdout.strip()).resolve()==(BASE/'db').resolve()
    active=owned()
    if sys.argv[1]=='status': print('任务19 MySQL：'+('运行中' if active else '未运行')); return
    if sys.argv[1]=='stop':
        if not active: raise SystemExit('未找到本任务运行中的实例，未停止任何服务。')
        subprocess.run([str(binary/'mysqladmin'),options,'shutdown'],check=True,stdout=subprocess.DEVNULL)
        print('已停止任务19独立MySQL实例。'); return
    if active: print('任务19实例已经运行。'); return
    log=(BASE/'server.log').open('a')
    proc=subprocess.Popen([str(binary/'mysqld'),'--no-defaults','--basedir='+info['basedir'],'--datadir='+str(BASE/'db'),'--socket='+info['socket'],'--port='+str(info['port']),'--bind-address=127.0.0.1','--mysqlx=0','--skip-log-bin','--pid-file='+str(BASE/'server.pid'),'--log-error='+str(BASE/'error.log')],stdout=log,stderr=log,start_new_session=True)
    for _ in range(120):
        if owned():
            info['pid']=proc.pid; (BASE/'instance.json').write_text(json.dumps(info,indent=2)); print('任务19独立MySQL已启动。'); return
        if proc.poll() is not None: raise SystemExit('启动失败，见data/mysql-local/error.log；未操作其他实例。')
        time.sleep(.25)
    raise SystemExit('启动超时，请检查本任务日志。')
if __name__=='__main__': main()
