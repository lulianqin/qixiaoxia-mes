package com.ruoyi.system.domain.mes.pro;

/**
 * 生产跟单模块常量
 *
 * @author qixiaoxia
 */
public class ProFollowConstants
{
    /** 跟单任务自动编码规则（V234） */
    public static final String RULE_CODE = "PRO_FOLLOW_CODE";

    /** 任务类型 */
    public static final String TYPE_FIRST_PHOTO = "FIRST_PHOTO";
    public static final String TYPE_PATROL = "PATROL";
    public static final String TYPE_FINISH_CONFIRM = "FINISH_CONFIRM";
    public static final String TYPE_RECPT_CONFIRM = "RECPT_CONFIRM";
    public static final String TYPE_SALES_CONFIRM = "SALES_CONFIRM";

    /** 触发方式 */
    public static final String TRIGGER_ON_START = "ON_START";
    public static final String TRIGGER_INTERVAL = "INTERVAL";
    public static final String TRIGGER_ON_EVENT = "ON_EVENT";

    /** 任务状态 */
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_DOING = "DOING";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_OVERDUE = "OVERDUE";
    public static final String STATUS_SKIPPED = "SKIPPED";
    public static final String STATUS_CANCELED = "CANCELED";

    /** 跟进对象类型 */
    public static final String TARGET_TASK = "TASK";
    public static final String TARGET_PRODUCT_RECPT = "PRODUCT_RECPT";
    public static final String TARGET_SALES_SHIPMENT = "SALES_SHIPMENT";
    public static final String TARGET_SALES_ORDER = "SALES_ORDER";

    /** 默认执行人 */
    public static final String ASSIGNEE_PROCESS_OWNER = "PROCESS_OWNER";
    public static final String ASSIGNEE_WORKORDER_OWNER = "WORKORDER_OWNER";
    public static final String ASSIGNEE_CREATOR = "CREATOR";

    /** 是/否 */
    public static final String YES = "Y";
    public static final String NO = "N";

    /** 待办类型（TodoTypeEnum.PRO_FOLLOW） */
    public static final String TODO_TYPE = "PRO_FOLLOW";

    /** 待办来源单据类型 */
    public static final String TODO_SOURCE_TYPE = "pro_follow_task";

    /** 照片串长度上限（images varchar(2000)） */
    public static final int MAX_IMAGES_LEN = 2000;

    /** 定时任务单次扫描上限 */
    public static final int SCAN_LIMIT = 500;

    private ProFollowConstants() {}
}
