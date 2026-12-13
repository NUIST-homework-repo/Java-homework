import com.campus.reservation.dao.*;
import com.campus.reservation.entity.*;
import com.campus.reservation.common.util.*;
import java.time.LocalDateTime;
import java.util.*;
import java.io.IOException;
/** 真实MySQL特有边界：字节级主键、UTF-8/纳秒、SQL参数化、回滚和不混存。 */
public final class DatabaseContractTest {
    private static int checks;
    private static void check(boolean ok) { if(!ok) { throw new AssertionError("数据库契约不满足，第"+checks+"项"); } checks++; }
    public static void main(String[] args) throws Exception {
        UserDao users=DaoFactory.getUserDao(); ResourceDao resources=DaoFactory.getResourceDao(); ReserveRecordDao records=DaoFactory.getReserveRecordDao();
        check(UserDao.class.isInterface()); check(ResourceDao.class.isInterface()); check(ReserveRecordDao.class.isInterface());
        check(users instanceof DBUserDao); check(resources instanceof DBResourceDao); check(records instanceof DBReserveRecordDao);
        check(users==DaoFactory.getUserDao()); check(resources==DaoFactory.getResourceDao());
        LocalDateTime time=LocalDateTime.of(2030,1,2,3,4,5,123456789);
        users.insert(new User("CaseUser","Demo123","student",time)); users.insert(new User("caseuser","Demo456","student",time));
        check(users.findAll().size()==2); check(users.findByUsername("CaseUser").get().getRegisterTime().equals(time));
        String id="资源' OR 1=1 --😀";
        resources.insert(new CampusResource(id,"名称\t换行\n表情😀","教室","AVAILABLE","楼\\层"));
        check(resources.findById(id).isPresent()); check(!resources.findById("' OR 1=1 --").isPresent());
        resources.update(new CampusResource(id,"新名😀","教室","DISABLED","位置")); check(resources.findById(id).get().getName().equals("新名😀"));
        byte[] before=TestStorage.snapshot(java.nio.file.Paths.get("user.txt"));
        List<User> bad=new ArrayList<>(users.findAll()); bad.add(new User("CaseUser","Demo789","student",time));
        try { users.saveAll(bad); throw new AssertionError("SQL主键重复应回滚"); } catch(IOException expected) { check(true); }
        check(Arrays.equals(before,TestStorage.snapshot(java.nio.file.Paths.get("user.txt")))); check(users.findAll().size()==2);
        users.update(new User("CaseUser","Changed123","student",time)); check(users.findByUsername("CaseUser").get().getPassword().equals("Changed123"));
        resources.delete(id); check(!resources.findById(id).isPresent()); users.delete("caseuser"); check(users.findAll().size()==1);
        for(String file:Arrays.asList("user.txt","resource.txt","reserve.txt")) { check(!java.nio.file.Files.exists(java.nio.file.Paths.get(file))); }
        System.out.println("PASS DatabaseContractTest: "+checks+" checks");
    }
}
