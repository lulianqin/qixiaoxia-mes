package com.ruoyi.system.domain.mes.ai;

import java.util.List;
import com.ruoyi.system.domain.mes.md.MdItemTypeAttr;

/**
 * AI 生产属性抽取请求：来源文本（印刷/包装/发货/备注）+ 目标属性 schema。
 *
 * @author qixiaoxia
 */
public class AiAttrExtractRequest
{
    /** 印刷要求 */
    private String printingReq;

    /** 包装要求 */
    private String packageReq;

    /** 发货要求 */
    private String shippingReq;

    /** 备注 */
    private String remark;

    /** 待抽取的生产属性定义（attrCode/attrName/attrUnit/widgetType/optionsJson） */
    private List<MdItemTypeAttr> attrs;

    public String getPrintingReq() { return printingReq; }
    public void setPrintingReq(String printingReq) { this.printingReq = printingReq; }

    public String getPackageReq() { return packageReq; }
    public void setPackageReq(String packageReq) { this.packageReq = packageReq; }

    public String getShippingReq() { return shippingReq; }
    public void setShippingReq(String shippingReq) { this.shippingReq = shippingReq; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<MdItemTypeAttr> getAttrs() { return attrs; }
    public void setAttrs(List<MdItemTypeAttr> attrs) { this.attrs = attrs; }
}
