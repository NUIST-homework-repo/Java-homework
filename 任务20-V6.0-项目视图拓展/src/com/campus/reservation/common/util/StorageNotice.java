package com.campus.reservation.common.util;
import java.util.ArrayList;
import java.util.List;
/** 存储提示队列只传递脱敏消息，由视图统一显示，不在DAO打印。 */
public final class StorageNotice {
    private static final List<String> MESSAGES = new ArrayList<>();
    private StorageNotice() { }
    /** 合并重复提示，避免后台失败刷屏；不接收底层异常或凭据。 */
    public static synchronized void add(String message) {
        if (!MESSAGES.contains(message)) { MESSAGES.add(message); }
    }
    /** 每条提示仅消费一次；持久故障仍由每次操作的Result反映。 */
    public static synchronized List<String> drain() {
        List<String> result = new ArrayList<>(MESSAGES); MESSAGES.clear(); return result;
    }
}
