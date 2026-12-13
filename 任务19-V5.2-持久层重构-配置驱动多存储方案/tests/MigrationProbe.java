import com.campus.reservation.common.util.*;
import com.campus.reservation.common.util.DbStore.Table;
import com.campus.reservation.dao.*;
import com.campus.reservation.entity.CampusResource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
/** 迁移验证只输出数量与散列，不输出业务字段、账号或配置。 */
public final class MigrationProbe {
    public static void main(String[] args) throws Exception {
        if(args.length>0 && args[0].equals("add")) {
            DaoFactory.getResourceDao().insert(new CampusResource("db-only","目标新增资源","教室","AVAILABLE","A1"));
        } else if(args.length>0 && args[0].equals("block")) { TestStorage.block("resource.txt"); }
        else if(args.length>0 && args[0].equals("unblock")) { TestStorage.unblock("resource.txt"); }
        for(Table table:Table.values()) {
            List<String[]> rows=DbStore.read(table); MessageDigest md=MessageDigest.getInstance("SHA-256");
            for(String[] row:rows) { md.update((RowCodec.line(row)+"\n").getBytes(StandardCharsets.UTF_8)); }
            StringBuilder hash=new StringBuilder(); for(byte b:md.digest()) { hash.append(String.format("%02x",b&255)); }
            System.out.println(table.name()+"="+rows.size()+":"+hash);
        }
    }
}
