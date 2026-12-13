"""在真实MySQL隔离测试库复用业务回归，禁止连接正式库；不输出凭据。"""
from pathlib import Path
import argparse,json,os,shutil,subprocess,uuid
TASK=Path(__file__).resolve().parent.parent

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--config',type=Path,required=True,help='仅campus_task19_test的本机配置')
    args=parser.parse_args()
    config=args.config.read_text()
    if '/campus_task19_test?' not in config: raise SystemExit('必须使用campus_task19_test隔离库，拒绝操作正式库')
    if not any((TASK/'lib').glob('mysql-connector-j-*.jar')): raise SystemExit('缺少官方MySQL Connector/J，请见lib/README.md')
    work=TASK/'data'/('db-test-'+uuid.uuid4().hex); classes=work/'classes'; classes.mkdir(parents=True)
    java=shutil.which('java'); javac=shutil.which('javac')
    version=subprocess.run([javac,'-version'],capture_output=True,text=True,check=True)
    release=[] if '1.8.' in version.stdout+version.stderr else ['--release','8']
    command=[javac,*release,'-encoding','UTF-8','-Xlint:all','-d',str(classes),*[str(p) for p in (TASK/'src').rglob('*.java')],*[str(p) for p in (TASK/'tests').glob('*.java')]]
    compiled=subprocess.run(command,capture_output=True,text=True); (work/'compile.log').write_text(compiled.stdout+compiled.stderr)
    if compiled.returncode: raise SystemExit('编译失败：'+str(work/'compile.log'))
    cp=str(classes)+os.pathsep+str(TASK/'lib/*'); results=[]
    def run(name,args,cwd):
        command=[java,'-Dfile.encoding=UTF-8','-cp',cp,*args]
        result=subprocess.run(command,cwd=cwd,capture_output=True,text=True,timeout=240)
        (work/(name+'.log')).write_text(result.stdout+result.stderr)
        results.append({'test':name,'exit':result.returncode,'output':result.stdout.strip(),'command':command})
        (work/'result.json').write_text(json.dumps({'jdk':(version.stdout+version.stderr).strip(),'results':results},ensure_ascii=False,indent=2))
        print(name+': '+('PASS' if result.returncode==0 else 'FAIL')+' '+result.stdout.strip(),flush=True)
        if result.returncode: raise SystemExit('测试失败，见 '+str(work/(name+'.log')))
    cases=['DatabaseContractTest','RegressionTest','StateMachineTest','MvcTest','StatisticsTest','OperationLogTest','ObjectReflectUtilTest','ReflectLogTest','ConcurrencyTest','AsyncTaskTest','PoolSaturationTest','AsyncUiTest','CollectionMonitorTest']
    for name in cases:
        cwd=work/name; cwd.mkdir(); (cwd/'application.properties').write_text(config+'\nstorageType=db\n'); (cwd/'application.properties').chmod(0o600)
        run(name+'-reset',['TestStorage','reset'],cwd)
        run(name,['TestLauncher',name],cwd)
        if name=='ConcurrencyTest': run('ConcurrencyRestart-business',['ConcurrencyRestartTest','business'],cwd)
        if name=='AsyncTaskTest': run('ConcurrencyRestart-logs',['ConcurrencyRestartTest','logs'],cwd)
    print('Database test records: '+str(work),flush=True)
if __name__=='__main__': main()
