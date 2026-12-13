"""验证配置回退、文件恢复以及真实MySQL双向迁移；业务文件全部隔离。"""
from pathlib import Path
import argparse,json,subprocess,shutil,os,uuid
TASK=Path(__file__).resolve().parent.parent

def main():
    parser=argparse.ArgumentParser(description=__doc__); parser.add_argument('--db-config',type=Path); args=parser.parse_args()
    work=TASK/'data'/('storage-test-'+uuid.uuid4().hex); classes=work/'classes'; classes.mkdir(parents=True)
    java=shutil.which('java'); javac=shutil.which('javac'); version=subprocess.run([javac,'-version'],capture_output=True,text=True,check=True)
    release=[] if '1.8.' in version.stdout+version.stderr else ['--release','8']
    subprocess.run([javac,*release,'-encoding','UTF-8','-Xlint:all','-d',str(classes),*[str(p) for p in (TASK/'src').rglob('*.java')],*[str(p) for p in (TASK/'tests').glob('*.java')]],check=True)
    cp=str(classes)+os.pathsep+str(TASK/'lib/*'); results=[]; checks=0
    def check(ok,label):
        nonlocal checks
        if not ok: raise AssertionError(label)
        checks+=1
    def directory(name,config=None,fixtures=False):
        cwd=work/name; cwd.mkdir()
        if config is not None: (cwd/'application.properties').write_text(config); (cwd/'application.properties').chmod(0o600)
        if fixtures:
            for name in ['user','resource','reserve']: shutil.copyfile(TASK/'samples'/(name+'-demo.txt'),cwd/(name+'.txt'))
        return cwd
    def run(name,cwd,klass='com.campus.reservation.SystemMain',arguments=(),expected=0):
        command=[java,'-Dfile.encoding=UTF-8','-cp',cp,klass,*arguments]
        result=subprocess.run(command,cwd=cwd,input='0\n',capture_output=True,text=True,timeout=25)
        output=result.stdout+result.stderr; (work/(name+'.log')).write_text(output)
        check(result.returncode==expected,name+' exit')
        check('Exception in thread' not in output and 'SQLException' not in output,name+' friendly error')
        results.append({'case':name,'exit':result.returncode,'expected':expected,'command':command})
        return output
    for name,config in [('missing',None),('invalid','storageType=invalid\n'),('bad-escape','storageType=\\uZZZZ\n'),('empty','storageType=file\n')]:
        cwd=directory(name,config); output=run(name,cwd)
        check((cwd/'user.txt').exists(),name+' file fallback')
        if name!='empty': check('存储提示' in output,name+' notice')
    cwd=directory('config-directory'); (cwd/'application.properties').mkdir(); run('config-directory',cwd)
    for name,config in [('no-driver','storageType=db\ndb.driver=missing.Driver\ndb.url=jdbc:mysql://127.0.0.1:1/test\n'),('bad-url','storageType=db\ndb.url=invalid\n')]:
        cwd=directory(name,config); run(name,cwd,expected=1); check(not (cwd/'user.txt').exists(),name+' no mixed file')
    cwd=directory('partial','storageType=file\n',True); path=cwd/'resource.txt'; before=path.read_bytes()+b'broken\n'; path.write_bytes(before)
    check('已恢复有效记录' in run('partial',cwd),'partial warning')
    backups=list((cwd/'data/recovery').rglob('resource.txt')); check(len(backups)==1 and backups[0].read_bytes()==before,'exact backup')
    check(b'broken' not in path.read_bytes(),'valid rows recovered'); run('partial-restart',cwd); check(len(list((cwd/'data/recovery').rglob('resource.txt')))==1,'repair idempotence')
    cwd=directory('conflict','storageType=file\n',True); path=cwd/'resource.txt'; first=path.read_text().splitlines()[0]; fields=first.split('\t'); fields[1]='conflict'; before=path.read_bytes()+('\t'.join(fields)+'\n').encode(); path.write_bytes(before)
    run('conflict',cwd,expected=1); check(path.read_bytes()==before,'conflict not overwritten')
    cwd=directory('admin-corrupt','storageType=file\n',True); path=cwd/'user.txt'; before=('student_only\tDemo123\tstudent\t2030-01-01T10:00\nbroken\n').encode(); path.write_bytes(before)
    run('admin-corrupt',cwd,expected=1); check(path.read_bytes()==before,'no default admin recovery')
    cwd=directory('invalid-utf8','storageType=file\n',True); (cwd/'resource.txt').write_bytes(b'\xff\xfe'); run('invalid-utf8',cwd,expected=1); check((cwd/'resource.txt').read_bytes()==b'\xff\xfe','invalid bytes preserved')
    if args.db_config:
        config=args.db_config.read_text()
        check('/campus_task19_test?' in config,'test-only database')
        cwd=directory('migrate',config,True); (cwd/'operation_log.txt').write_text('test-log-untouched\n')
        run('reset',cwd,'TestStorage',['reset'])
        run('import',cwd,'com.campus.reservation.view.MigrationMain',['file-to-db'])
        one=run('snapshot1',cwd,'MigrationProbe')
        run('import-again',cwd,'com.campus.reservation.view.MigrationMain',['file-to-db']); check(run('snapshot2',cwd,'MigrationProbe')==one,'idempotent import')
        run('target-new',cwd,'MigrationProbe',['add']); expanded=run('snapshot3',cwd,'MigrationProbe')
        run('merge',cwd,'com.campus.reservation.view.MigrationMain',['file-to-db']); check(run('snapshot4',cwd,'MigrationProbe')==expanded,'target new records preserved')
        original=(cwd/'resource.txt').read_bytes(); (cwd/'resource.txt').write_text((cwd/'resource.txt').read_text().replace('AVAILABLE','DISABLED',1))
        conflict=(cwd/'resource.txt').read_bytes(); run('migration-conflict',cwd,'com.campus.reservation.view.MigrationMain',['file-to-db'],1); check(run('snapshot5',cwd,'MigrationProbe')==expanded,'conflict database unchanged'); check((cwd/'resource.txt').read_bytes()==conflict,'conflict source preserved'); (cwd/'resource.txt').write_bytes(original)
        run('block',cwd,'MigrationProbe',['block']); run('sql-rollback',cwd,'com.campus.reservation.view.MigrationMain',['file-to-db'],1); run('unblock',cwd,'MigrationProbe',['unblock']); check(run('snapshot6',cwd,'MigrationProbe')==expanded,'migration transaction rollback')
        (cwd/'user.txt').unlink(); run('missing-source',cwd,'com.campus.reservation.view.MigrationMain',['file-to-db']); check(run('snapshot7',cwd,'MigrationProbe')==expanded,'missing source not deletion')
        export=directory('export',config); run('export',export,'com.campus.reservation.view.MigrationMain',['db-to-file']); files={name:(export/name).read_bytes() for name in ['user.txt','resource.txt','reserve.txt']}
        check(len(files['resource.txt'].splitlines())==5,'export target new row'); run('export-again',export,'com.campus.reservation.view.MigrationMain',['db-to-file']); check(all((export/name).read_bytes()==data for name,data in files.items()),'export idempotent')
        (export/'application.properties').write_text('storageType=file\n'); run('file-restart',export); check((cwd/'operation_log.txt').read_text()=='test-log-untouched\n','logs unchanged by migration')
        for name,bad in [('db-offline',config.replace(':33319/',':1/')),('db-credentials',config+'\ndb.password=NOT_THE_PASSWORD\n')]:
            badcwd=directory(name,bad); out=run(name,badcwd,expected=1); check(not (badcwd/'user.txt').exists(),'DB failure no fallback'); check('NOT_THE_PASSWORD' not in out,'no credential output')
    (work/'result.json').write_text(json.dumps({'result':'PASS','checks':checks,'dbTested':bool(args.db_config),'results':results},ensure_ascii=False,indent=2))
    print('PASS storage config/recovery/migration checks='+str(checks)+'; records='+str(work),flush=True)
if __name__=='__main__': main()
