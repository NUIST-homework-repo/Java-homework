package com.campus.reservation.dao;
import com.campus.reservation.entity.*;
import com.campus.reservation.enums.*;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.stream.Collectors;
import com.campus.reservation.common.util.DbStore.Table;
import static com.campus.reservation.utils.FileUtil.*;
/** 纯编解码工具：沿用原文件校验，迁移不触发DAO单例或默认管理员。 */
public final class RowCodec {
    private RowCodec() { }
    /** 解析并规范化历史八列预约为十列，不虚构审核时间。 */
    public static String[] parse(Table table,String line,int number) throws IOException {
        switch(table) {
            case USER: return encode(parseUser(line,number));
            case RESOURCE: return encode(parseResource(line,number));
            default: return encode(parseReserveRecord(line,number));
        }
    }
    /** SQL与文本共用完整字段，所有null兼容原文件的空文本语义。 */
    public static String[] encode(Object value) {
        String[] row;
        if(value instanceof User) {
            User r=(User)value; row=new String[]{r.getUsername(),r.getPassword(),r.getRole(),r.getRegisterTime().toString()};
        } else if(value instanceof CampusResource) {
            CampusResource r=(CampusResource)value; row=new String[]{r.getId(),r.getName(),r.getType(),r.getStatus(),r.getLocation()};
        } else {
            ReserveRecord r=(ReserveRecord)value;
            row=new String[]{r.getRecordId(),r.getResourceId(),r.getApplicantUsername(),r.getApplyTime().toString(),r.getReserveStartTime().toString(),r.getReserveEndTime().toString(),(r.getStatus()==null?"":r.getStatus().name()),r.getRemark(),r.getRejectReason(),r.getAuditTime()==null?"":r.getAuditTime().toString()};
        }
        for(int i=0;i<row.length;i++) { if(row[i]==null) { row[i]=""; } } return row;
    }
    public static String line(String[] row) { return Arrays.stream(row).map(v->escape(v)).collect(Collectors.joining("\t")); }
    public static User parseUser(String line, int lineNumber) throws IOException {
        String[] fields = line.split("\t", -1);
        if (fields.length != 4) {
            throw new IOException("user.txt 第 " + lineNumber + " 行应包含四列。");
        }
        try {
            String username = unescape(fields[0]);
            String password = unescape(fields[1]);
            String role = unescape(fields[2]);
            if (username.isEmpty() || password.isEmpty()
                    || !("admin".equals(role) || "student".equals(role))) {
                throw new IllegalArgumentException("字段缺失或角色无效");
            }
            return new User(username, password, role, LocalDateTime.parse(fields[3]));
        } catch (RuntimeException e) {
            throw new IOException("user.txt 第 " + lineNumber + " 行字段格式错误。", e);
        }
    }
    public static CampusResource parseResource(String line, int lineNumber) throws IOException {
        String[] fields = line.split("\t", -1);
        if (fields.length != 5) {
            throw new IOException("resource.txt 第 " + lineNumber + " 行应包含五列。");
        }
        try {
            String id = unescape(fields[0]);
            String name = unescape(fields[1]);
            String type = unescape(fields[2]);
            String status = unescape(fields[3]);
            String location = unescape(fields[4]);
            if (id.trim().isEmpty() || name.trim().isEmpty()
                    || !("教室".equals(type) || "实验室".equals(type)
                    || "设备".equals(type) || "场地".equals(type))
                    || !(ResourceStatus.AVAILABLE.name().equals(status) || ResourceStatus.OCCUPIED.name().equals(status)
                    || ResourceStatus.DISABLED.name().equals(status))) {
                throw new IllegalArgumentException("资源字段无效");
            }
            return new CampusResource(id, name, type, status, location);
        } catch (RuntimeException e) {
            throw new IOException("resource.txt 第 " + lineNumber + " 行字段格式错误。", e);
        }
    }
    public static ReserveRecord parseReserveRecord(String line, int lineNumber) throws IOException {
        String[] fields = line.split("\t", -1);
        if (fields.length != 8 && fields.length != 10) {
            throw new IOException("reserve.txt 第 " + lineNumber + " 行应包含八列或十列。");
        }
        try {
            String recordId = unescape(fields[0]);
            String resourceId = unescape(fields[1]);
            String applicantUsername = unescape(fields[2]);
            LocalDateTime applyTime = LocalDateTime.parse(fields[3]);
            LocalDateTime reserveStartTime = LocalDateTime.parse(fields[4]);
            LocalDateTime reserveEndTime = LocalDateTime.parse(fields[5]);
            ReserveStatus status = ReserveStatus.valueOf(fields[6]);
            String remark = unescape(fields[7]);
            String rejectReason = fields.length == 10 ? unescape(fields[8])
                    : (status == ReserveStatus.REJECT ? remark : "");
            LocalDateTime auditTime = fields.length == 10 && !fields[9].isEmpty()
                    ? LocalDateTime.parse(fields[9]) : null;
            if (recordId.trim().isEmpty() || resourceId.trim().isEmpty()
                    || applicantUsername.trim().isEmpty() || status == null
                    || reserveStartTime.isAfter(reserveEndTime)) {
                throw new IllegalArgumentException("预约字段无效");
            }
            return new ReserveRecord(recordId, resourceId, applicantUsername, applyTime,
                    reserveStartTime, reserveEndTime, status, remark, rejectReason, auditTime);
        } catch (DateTimeParseException | IllegalArgumentException e) {
            throw new IOException("reserve.txt 第 " + lineNumber + " 行字段格式错误。", e);
        }
    }
}
