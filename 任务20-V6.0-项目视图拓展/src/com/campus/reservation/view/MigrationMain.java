package com.campus.reservation.view;
import com.campus.reservation.common.util.StorageMigration;
import java.io.IOException;
/** 独立维护入口：先关闭业务进程，再显式选择迁移方向；日志文件不切换存储。 */
public final class MigrationMain {
    private MigrationMain() { }
    public static void main(String[] args) {
        if(args.length!=1 || !(args[0].equals("file-to-db")||args[0].equals("db-to-file"))) {
            System.out.println("用法：MigrationMain file-to-db | db-to-file；操作前关闭本任务全部业务进程。");
            System.exit(2); return;
        }
        try {
            System.out.println("迁移完成；备份与数量记录："+StorageMigration.migrate(args[0].equals("file-to-db")));
        } catch(IOException | RuntimeException e) {
            MainView.showStorageNotices();
            System.out.println("迁移未完成，请检查data/storage-migration备份、配置和数据库；未清空数据，不显示底层凭据。");
            System.exit(1);
        }
    }
}
