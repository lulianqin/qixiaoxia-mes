package com.ruoyi.system.service.mes.pro;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.domain.mes.pro.ProFeedback;
import com.ruoyi.system.domain.mes.wm.WmIssueHeader;
import com.ruoyi.system.domain.mes.wm.WmIssueLine;
import com.ruoyi.system.domain.mes.wm.WmRtIssue;
import com.ruoyi.system.domain.mes.wm.WmRtIssueLine;
import com.ruoyi.system.mapper.mes.pro.ProFeedbackMapper;
import com.ruoyi.system.mapper.mes.wm.WmIssueHeaderMapper;
import com.ruoyi.system.mapper.mes.wm.WmIssueLineMapper;
import com.ruoyi.system.mapper.mes.wm.WmRtIssueLineMapper;
import com.ruoyi.system.mapper.mes.wm.WmRtIssueMapper;
import com.ruoyi.system.service.mes.wm.IWmRtIssueService;

/**
 * 报工退料联动：一张报工最多一张退料单，报工提交维护草稿，审核独立过账。
 *
 * <p>与手工退料的区别：报工来源退料单带 feedback_id，不参与"同一领料单只能一张未过账"
 * 的互斥检查（见 WmRtIssueServiceImpl#insertWmRtIssue）。</p>
 *
 * @author qixiaoxia
 * @date 2026-12-05
 */
@Service
public class ProFeedbackReturnService {

    @Autowired private WmRtIssueMapper rtIssueMapper;
    @Autowired private WmRtIssueLineMapper rtLineMapper;
    @Autowired private WmIssueHeaderMapper issueHeaderMapper;
    @Autowired private WmIssueLineMapper issueLineMapper;
    @Autowired private IWmRtIssueService rtIssueService;
    @Autowired private ProFeedbackMapper feedbackMapper;

    /**
     * 保存报工退料草稿。退料行为空时删除未过账草稿并清空报工关联。
     *
     * @return 退料单；无退料返回 null
     */
    public WmRtIssue saveDraft(ProFeedback fb, List<WmRtIssueLine> lines) {
        boolean empty = lines == null || lines.isEmpty();
        if (empty) {
            if (fb.getRtIssueId() != null) {
                deleteDraft(fb.getRtIssueId());
                clearFeedbackRtRef(fb);
            }
            return null;
        }
        WmRtIssue rt;
        if (fb.getRtIssueId() != null) {
            rt = rtIssueMapper.selectWmRtIssueByRtId(fb.getRtIssueId());
            if (rt == null) {
                throw new ServiceException("报工关联的退料单不存在，请刷新后重试");
            }
            if (!"DRAFT".equals(rt.getStatus())) {
                throw new ServiceException("退料单[" + rt.getRtCode() + "]已过账，不能再修改报工退料");
            }
            rtLineMapper.deleteWmRtIssueLineByRtId(rt.getRtId());
            List<WmRtIssueLine> fixed = prepareLines(rt, fb, lines);
            for (WmRtIssueLine l : fixed) {
                rtLineMapper.insertWmRtIssueLine(l);
            }
            rt.setLines(fixed);
            rt.setQuantityTotal(sum(fixed));
            rt.setUpdateBy(SecurityUtils.getUsername());
            rt.setUpdateTime(DateUtils.getNowDate());
            rtIssueMapper.updateWmRtIssue(rt);
        } else {
            rt = new WmRtIssue();
            rt.setRtCode("RT" + System.currentTimeMillis());
            rt.setRtName((fb.getWorkorderName() != null ? fb.getWorkorderName() : "生产报工") + "-退料");
            rt.setFeedbackId(fb.getRecordId());
            rt.setProcessId(fb.getProcessId());
            rt.setProcessCode(fb.getProcessCode());
            rt.setIssueId(lines.get(0).getIssueId());
            rt.setWorkorderId(fb.getWorkorderId());
            rt.setWorkorderCode(fb.getWorkorderCode());
            rt.setWorkorderName(fb.getWorkorderName());
            rt.setWorkstationId(fb.getWorkstationId());
            rt.setWorkstationCode(fb.getWorkstationCode());
            rt.setWorkstationName(fb.getWorkstationName());
            rt.setRtDate(new Date());
            rt.setStatus("DRAFT");
            rt.setCreateBy(SecurityUtils.getUsername());
            rt.setCreateTime(DateUtils.getNowDate());
            List<WmRtIssueLine> fixed = prepareLines(rt, fb, lines);
            rt.setLines(fixed);
            rt.setQuantityTotal(sum(fixed));
            // insertWmRtIssue 内部头行一次性原子落库并触发 RQC
            rtIssueService.insertWmRtIssue(rt);
            fb.setRtIssueId(rt.getRtId());
            fb.setRtIssueCode(rt.getRtCode());
            persistFeedbackRtRef(fb);
        }
        return rt;
    }

    /** 审核过账；草稿单不存在则跳过 */
    public void postDraft(Long rtId) {
        if (rtId == null) return;
        WmRtIssue rt = rtIssueMapper.selectWmRtIssueByRtId(rtId);
        if (rt == null || !"DRAFT".equals(rt.getStatus())) return;
        rtIssueService.executeReturn(rtId);
    }

    /** 删除未过账草稿；已过账禁止删除 */
    public void deleteDraft(Long rtId) {
        WmRtIssue rt = rtIssueMapper.selectWmRtIssueByRtId(rtId);
        if (rt == null) return;
        if (!"DRAFT".equals(rt.getStatus())) {
            throw new ServiceException("退料单[" + rt.getRtCode() + "]已过账，不能删除报工");
        }
        rtLineMapper.deleteWmRtIssueLineByRtId(rtId);
        rtIssueMapper.deleteWmRtIssueByRtId(rtId);
    }

    /** 报工删除后清空退料关联（不抛异常，供删除流程兜底） */
    public void deleteDraftQuietly(Long rtId) {
        try {
            deleteDraft(rtId);
        } catch (Exception ignored) {
            // 已过账等异常由调用方决定（删除报工前已校验）
        }
    }

    private List<WmRtIssueLine> prepareLines(WmRtIssue rt, ProFeedback fb, List<WmRtIssueLine> lines) {
        List<WmRtIssueLine> fixed = new ArrayList<>();
        for (WmRtIssueLine l : lines) {
            if (l.getQuantityRt() == null || l.getQuantityRt().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (l.getItemId() == null) {
                throw new ServiceException("退料明细缺少物料");
            }
            l.setRtId(rt.getRtId());
            l.setFeedbackId(fb.getRecordId());
            l.setProcessId(fb.getProcessId());
            l.setProcessCode(fb.getProcessCode());
            if (l.getIssueId() == null) l.setIssueId(resolveIssueId(fb));
            if (l.getWarehouseId() == null) l.setWarehouseId(resolveWarehouse(l));
            // 退料单位必须取物料/领料行的主单位（kg），不能取报工产出单位（米/个）
            resolveUnitFromIssue(l);
            l.setCreateBy(SecurityUtils.getUsername());
            l.setCreateTime(DateUtils.getNowDate());
            fixed.add(l);
        }
        if (fixed.isEmpty()) {
            throw new ServiceException("退料数量必须大于 0");
        }
        if (rt.getIssueId() == null) {
            rt.setIssueId(fixed.get(0).getIssueId());
        }
        if (rt.getWarehouseId() == null) {
            rt.setWarehouseId(fixed.get(0).getWarehouseId());
        }
        if (rt.getIssueCode() == null) {
            rt.setIssueCode(resolveIssueCode(rt.getIssueId()));
        }
        return fixed;
    }

    /** 退料单位取领料行主单位；找不到则拒绝，避免用产出单位回写库存 */
    private void resolveUnitFromIssue(WmRtIssueLine l) {
        if (l.getUnitOfMeasure() != null && !l.getUnitOfMeasure().isEmpty()) return;
        WmIssueLine il = null;
        if (l.getIssueLineId() != null) {
            il = issueLineMapper.selectWmIssueLineByLineId(l.getIssueLineId());
        }
        if (il == null && l.getIssueId() != null && l.getItemId() != null) {
            WmIssueLine q = new WmIssueLine();
            q.setIssueId(l.getIssueId());
            q.setItemId(l.getItemId());
            List<WmIssueLine> ls = issueLineMapper.selectWmIssueLineList(q);
            if (ls != null && !ls.isEmpty()) il = ls.get(0);
        }
        if (il != null) {
            l.setIssueLineId(il.getLineId());
            l.setUnitOfMeasure(il.getUnitOfMeasure());
            l.setUnitName(il.getUnitName());
            return;
        }
        throw new ServiceException("退料物料[" + (l.getItemCode() != null ? l.getItemCode() : l.getItemId())
                + "]在领料单中不存在，无法确定退料单位");
    }

    private Long resolveWarehouse(WmRtIssueLine l) {
        if (l.getIssueLineId() != null) {
            WmIssueLine il = issueLineMapper.selectWmIssueLineByLineId(l.getIssueLineId());
            if (il != null && il.getWarehouseId() != null) return il.getWarehouseId();
        }
        if (l.getIssueId() != null) {
            WmIssueHeader h = issueHeaderMapper.selectWmIssueHeaderByIssueId(l.getIssueId());
            if (h != null && h.getWarehouseId() != null) return h.getWarehouseId();
        }
        throw new ServiceException("退料明细缺少仓库，请选择退料仓库");
    }

    /** 报工未指定领料单时，优先取该工序已发料的领料单，其次取工单第一张已发料领料单 */
    private Long resolveIssueId(ProFeedback fb) {
        List<WmIssueHeader> issued = loadIssuedIssues(fb.getWorkorderId(), "ISSUED");
        if (issued.isEmpty()) {
            issued = loadIssuedIssues(fb.getWorkorderId(), "POSTED");
        }
        if (issued.isEmpty()) {
            throw new ServiceException("该工单没有已发料领料单，不能登记退料");
        }
        for (WmIssueHeader h : issued) {
            if (fb.getProcessId() != null && fb.getProcessId().equals(h.getProcessId())) {
                return h.getIssueId();
            }
        }
        return issued.get(0).getIssueId();
    }

    private List<WmIssueHeader> loadIssuedIssues(Long workorderId, String status) {
        WmIssueHeader q = new WmIssueHeader();
        q.setWorkorderId(workorderId);
        q.setStatus(status);
        List<WmIssueHeader> list = issueHeaderMapper.selectWmIssueHeaderList(q);
        return list != null ? list : new ArrayList<>();
    }

    private String resolveIssueCode(Long issueId) {
        if (issueId == null) return null;
        WmIssueHeader h = issueHeaderMapper.selectWmIssueHeaderByIssueId(issueId);
        return h != null ? h.getIssueCode() : null;
    }

    private BigDecimal sum(List<WmRtIssueLine> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (WmRtIssueLine l : lines) {
            if (l.getQuantityRt() != null) total = total.add(l.getQuantityRt());
        }
        return total;
    }

    private void clearFeedbackRtRef(ProFeedback fb) {
        feedbackMapper.clearFeedbackRtRef(fb.getRecordId());
        fb.setRtIssueId(null);
        fb.setRtIssueCode(null);
    }

    private void persistFeedbackRtRef(ProFeedback fb) {
        ProFeedback upd = new ProFeedback();
        upd.setRecordId(fb.getRecordId());
        upd.setRtIssueId(fb.getRtIssueId());
        upd.setRtIssueCode(fb.getRtIssueCode());
        feedbackMapper.updateProFeedback(upd);
    }
}
