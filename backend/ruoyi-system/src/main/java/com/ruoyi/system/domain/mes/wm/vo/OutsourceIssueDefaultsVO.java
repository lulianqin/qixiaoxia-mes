package com.ruoyi.system.domain.mes.wm.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.ruoyi.system.domain.mes.wm.WmOutsourceIssueLine;

/**
 * 发料明细默认值：加工单执行发料前，按工单 工序BOM + 产品BOM + 产品本身 生成的可编辑发料行。
 *
 * @author qixiaoxia
 */
public class OutsourceIssueDefaultsVO
{
    /** 产品信息（供「发产品本身」按钮使用） */
    private Long productId;
    private String productCode;
    private String productName;
    private String productSpecification;
    private String productUnitOfMeasure;
    private String productUnitName;
    private BigDecimal productQuantity;

    /** 默认发料行（已按 FIFO 预填仓库/批次，可编辑） */
    private List<WmOutsourceIssueLine> lines = new ArrayList<>();

    public Long getProductId() { return productId; }
    public void setProductId(Long v) { this.productId = v; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String v) { this.productCode = v; }
    public String getProductName() { return productName; }
    public void setProductName(String v) { this.productName = v; }
    public String getProductSpecification() { return productSpecification; }
    public void setProductSpecification(String v) { this.productSpecification = v; }
    public String getProductUnitOfMeasure() { return productUnitOfMeasure; }
    public void setProductUnitOfMeasure(String v) { this.productUnitOfMeasure = v; }
    public String getProductUnitName() { return productUnitName; }
    public void setProductUnitName(String v) { this.productUnitName = v; }
    public BigDecimal getProductQuantity() { return productQuantity; }
    public void setProductQuantity(BigDecimal v) { this.productQuantity = v; }
    public List<WmOutsourceIssueLine> getLines() { return lines; }
    public void setLines(List<WmOutsourceIssueLine> v) { this.lines = v; }
}
