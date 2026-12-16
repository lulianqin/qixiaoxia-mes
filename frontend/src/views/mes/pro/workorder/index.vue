<template>
  <div class="app-container">
    <el-form :model="queryParams" ref="queryForm" size="small" :inline="true" v-show="showSearch" label-width="80px"><el-form-item label="工单编码" prop="workorderCode"><el-input v-model="queryParams.workorderCode" placeholder="请输入" clearable @keyup.enter="handleQuery" /></el-form-item><el-form-item label="产品名称" prop="productName"><el-input v-model="queryParams.productName" placeholder="请输入" clearable @keyup.enter="handleQuery" /></el-form-item><el-form-item label="工单状态" prop="status"><el-select v-model="queryParams.status" placeholder="请选择" clearable><el-option label="待生产" value="PREPARE" /><el-option label="生产中" value="PRODUCING" /><el-option label="已完成" value="COMPLETED" /><el-option label="已取消" value="CANCEL" /><el-option label="已关闭" value="CLOSED" /></el-select></el-form-item><el-form-item><el-button type="primary" icon="Search" size="small" @click="handleQuery">搜索</el-button><el-button icon="Refresh" size="small" @click="resetQuery">重置</el-button></el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5"><el-button type="primary" plain icon="Plus" size="small" @click="handleAdd" v-hasPermi="['mes:pro:workorder:add']">新增</el-button></el-col>
      <el-col :span="1.5"><el-button type="danger" plain icon="Delete" size="small" :disabled="multiple" @click="handleDelete" v-hasPermi="['mes:pro:workorder:remove']">删除</el-button></el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="workorderList" @selection-change="handleSelectionChange" border>
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="工单编码" align="center" prop="workorderCode" width="170">
        <template #default="scope">
          <div>{{ scope.row.workorderCode }}</div>
          <el-tag v-if="openStateMap[String(scope.row.workorderId)]?.openCount" type="danger" size="small" effect="plain" class="mt2 ex-tag"
            @click.stop="showExceptions(scope.row)">
            异常{{ openStateMap[String(scope.row.workorderId)].openCount }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="工单名称" align="center" prop="workorderName" min-width="200" :show-overflow-tooltip="true"><template #default="scope"><el-button link @click="handleView(scope.row)" v-hasPermi="['mes:pro:workorder:query']">{{ scope.row.workorderName }}</el-button></template></el-table-column>
      <el-table-column label="来源销售订单" align="center" prop="sourceCode" width="180" :show-overflow-tooltip="true" />
      <el-table-column label="产品" align="center" prop="productName" min-width="200" :show-overflow-tooltip="true" />
      <el-table-column label="产品线(工艺路线)" align="center" prop="routeName" min-width="200" :show-overflow-tooltip="true" />
      <el-table-column label="工单负责人" align="center" prop="ownerName" width="110" :show-overflow-tooltip="true" />
      <el-table-column label="计划数量" align="center" prop="quantity" width="90" :show-overflow-tooltip="true" />
      <el-table-column label="已生产" align="center" prop="quantityProduced" width="80" :show-overflow-tooltip="true" />
      <el-table-column label="工序进度" align="center" min-width="560">
        <template #default="scope">
          <div v-if="scope.row.steps && scope.row.steps.length" class="proc-timeline">
            <template v-for="(s,i) in scope.row.steps" :key="i">
              <el-tooltip :content="stepTip(scope.row, s, i)" placement="top">
                <span class="proc-chip" :class="stepChipClass(scope.row, s, i)" @click="goWorkorderBoard(scope.row)">
                  <span>{{ s.processName }}</span><em>{{ stepPct(s) }}%</em>
                </span>
              </el-tooltip>
              <span v-if="i < scope.row.steps.length - 1" class="proc-link" :class="stepChipClass(scope.row, s, i)" />
            </template>
          </div>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="当前工序" align="center" min-width="120">
        <template #default="scope">
          <el-tag v-if="scope.row.currentStage==='PRODUCING'" size="small" type="warning">{{ scope.row.currentProcessName || '生产中' }}</el-tag>
          <el-tag v-else-if="scope.row.currentStage==='PENDING_COMPLETE'" size="small" type="success">待完工</el-tag>
          <el-tag v-else-if="scope.row.currentStage==='PENDING'" size="small" type="info">待开工·{{ scope.row.currentProcessName || '—' }}</el-tag>
          <el-tag v-else-if="scope.row.currentStage==='UNSCHEDULED'" size="small" type="info">未排产</el-tag>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="预计完工" align="center" width="140" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.estimatedEndTime ? parseTime(scope.row.estimatedEndTime, '{y}-{m}-{d} {h}:{i}') : '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="剩余工时" align="center" width="90" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ formatRemaining(scope.row.remainingMinutes) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="按期" align="center" width="80">
        <template #default="scope">
          <el-tag v-if="scope.row.onTime===true" size="small" type="success">按计划</el-tag>
          <el-tag v-else-if="scope.row.onTime===false" size="small" type="danger">将延期</el-tag>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" prop="status" width="80" :show-overflow-tooltip="true"><template #default="scope"><span :style="{color: statusColor[scope.row.status]}">{{ statusMap[scope.row.status] || scope.row.status }}</span></template></el-table-column>
      <el-table-column label="需求日期" align="center" prop="requestDate" width="180" :show-overflow-tooltip="true"><template #default="scope"><span>{{ parseTime(scope.row.requestDate, '{y}-{m}-{d}') }}</span></template></el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="180" :show-overflow-tooltip="true"><template #default="scope"><span>{{ parseTime(scope.row.createTime, '{y}-{m}-{d} {h}:{i}:{s}') }}</span></template></el-table-column>
      <el-table-column label="操作" align="center" width="300" fixed="right" class-name="small-padding fixed-width compact-actions">
        <template #default="scope">
          <el-button link type="warning" size="small" @click="handleCheckMaterial(scope.row)">齐套</el-button>
          <el-button link type="success" size="small" v-if="scope.row.status==='PREPARE' || scope.row.status==='PRODUCING'" @click="handleSchedule(scope.row)" v-hasPermi="['mes:pro:task:add']">排产</el-button>
          <el-button link type="primary" size="small" v-if="scope.row.status==='PREPARE'" @click="handleStart(scope.row)" v-hasPermi="['mes:pro:workorder:edit']">开工</el-button>
          <el-button link type="primary" size="small" v-if="scope.row.status==='PREPARE'" @click="handleUpdate(scope.row)" v-hasPermi="['mes:pro:workorder:edit']">修改</el-button>
          <el-button link type="success" size="small" @click="handleFlowSheet(scope.row)" v-hasPermi="['mes:pro:workorder:flowSheet']">流转单</el-button>
          <el-button link type="warning" size="small" @click="goWorkorderBoard(scope.row)">看板</el-button>
          <el-button link type="primary" size="small" @click="handleView(scope.row)">查看</el-button>
          <el-button link type="primary" size="small" @click="handleCopy(scope.row)" v-hasPermi="['mes:pro:workorder:add']">复制</el-button>
          <el-button link type="danger" size="small" v-if="scope.row.status==='PREPARE' || scope.row.status==='PRODUCING'" @click="handleCancel(scope.row)" v-hasPermi="['mes:pro:workorder:edit']">取消</el-button>
          <el-button link type="primary" size="small" v-if="scope.row.status==='PREPARE'" @click="handleDelete(scope.row)" v-hasPermi="['mes:pro:workorder:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <pagination v-show="total>0" :total="total" v-model:current-page="queryParams.pageNum" v-model:page-size="queryParams.pageSize" @pagination="getList" />

    <FlowSheetDialog v-model="flowSheetOpen" :workorder-id="flowSheetWorkorderId" @success="getList" />

    <!-- 工单异常明细：列表「异常N」角标点击查看 -->
    <el-dialog v-model="exceptionDialogOpen" :title="`工单 ${exceptionDialogCode} 的异常单`" width="760px" append-to-body>
      <el-table v-if="exceptionDialogList.length" :data="exceptionDialogList" size="small" border>
        <el-table-column label="异常单号" width="150" align="center">
          <template #default="{ row }">
            <el-button link type="danger" @click="goExceptionDetail(row)">{{ row.exceptionCode }}</el-button>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="110" align="center">
          <template #default="{ row }"><dict-tag :options="exceptionTypeOptions" :value="row.exceptionType" /></template>
        </el-table-column>
        <el-table-column label="工序" prop="processName" min-width="100" align="center">
          <template #default="{ row }">{{ row.processName || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }"><dict-tag :options="exceptionStatusOptions" :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="发生时间" width="150" align="center">
          <template #default="{ row }">{{ parseTime(row.occurTime, '{y}-{m}-{d} {h}:{i}') }}</template>
        </el-table-column>
        <el-table-column label="说明" prop="description" min-width="160" show-overflow-tooltip />
      </el-table>
      <el-empty v-else description="暂无未关闭异常" :image-size="60" />
      <template #footer><el-button @click="exceptionDialogOpen = false">关 闭</el-button></template>
    </el-dialog>

    <!-- 新增/编辑弹窗 — 2 Step 向导 -->
    <el-dialog :title="title" v-model="open" width="1000px" append-to-body @close="cancel">
      <!-- E5：未关闭异常警示区（查看态），存在未关闭异常时工单完工将被硬拦 -->
      <el-alert v-if="optType==='view' && openExceptions.length" type="error" :closable="false" show-icon class="mb8">
        <template #title>该工单有 {{ openExceptions.length }} 条异常未关闭，完工将被硬拦</template>
        <template #default>
          <div v-for="ex in openExceptions" :key="ex.exceptionId" class="ex-line">
            <el-button link type="danger" @click="goExceptionDetail(ex)">⚠ {{ ex.exceptionCode }}</el-button>
            <span class="ex-meta">{{ ex.processName || '-' }} · {{ parseTime(ex.occurTime, '{m}-{d} {h}:{i}') }}</span>
            <el-button link type="danger" @click="goExceptionDetail(ex)">前往处理 ›</el-button>
          </div>
        </template>
      </el-alert>
      <el-steps :active="step" finish-status="success" simple style="margin-bottom:20px" v-if="optType==='add' || optType==='edit'">
        <el-step title="基本信息" /><el-step title="工序明细" />
      </el-steps>

      <!-- Step 1: 基本信息 -->
      <el-form ref="form" :model="form" :rules="rules" label-width="110px" v-show="step===1">
        <el-row>
          <el-col :span="16">
            <el-form-item label="工单编码" prop="workorderCode">
              <el-input v-model="form.workorderCode" placeholder="请输入" :disabled="optType!=='add'" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label-width="80">
              <el-switch v-model="autoGenFlag" @change="handleAutoGenChange" v-if="optType==='add'" />
              <span style="margin-left:6px;font-size:12px;color:#909399">自动生成</span>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-if="form.sourceCode">
          <el-col :span="16">
            <el-form-item label="来源销售订单">
              <el-input v-model="form.sourceCode" disabled />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="工单名称" prop="workorderName">
              <el-input v-model="form.workorderName" placeholder="请输入" :disabled="optType==='view'" maxlength="255" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="工单类型" prop="workorderType">
              <el-radio-group v-model="form.workorderType" :disabled="optType==='view'">
                <el-radio label="SELF">自制</el-radio>
                <el-radio label="OUTSOURCE">外协</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
                <el-row>
          <el-col :span="12">
            <el-form-item label="产品物料" prop="productId">
              <el-row :gutter="8" v-if="optType!=='view'">
                <el-col :span="18"><el-input :model-value="productDisplayName" placeholder="请选择产品" disabled /></el-col>
                <el-col :span="6"><el-button type="primary" icon="Search" size="small" @click="$refs.itemSelectRef.open()">选择</el-button></el-col>
              </el-row>
              <el-input v-else :model-value="productDisplayName" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="产品线(工艺路线)" prop="prorouteId">
              <el-select v-model="prorouteId" placeholder="请先选择产品" style="width:100%" @change="onRouteChange">
                <el-option v-for="r in routeOptions" :key="r.recordId" :label="(r._routeName || '路线#'+r.routeId) + ' — ' + r.itemName" :value="r.recordId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="工单负责人" prop="ownerId">
              <el-select v-model="form.ownerId" style="width: 100%" filterable remote clearable
                :remote-method="searchOwners" :loading="ownerLoading"
                placeholder="未设置时任务必须单独指定负责人" :disabled="optType==='view'">
                <el-option v-for="u in ownerOptions" :key="u.userId"
                  :label="u.nickName || u.userName" :value="u.userId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row><el-col :span="12"><el-form-item label="计划数量" prop="quantity"><el-input-number v-model="form.quantity" :min="1" style="width:100%" :disabled="optType==='view'" /></el-form-item></el-col><el-col :span="12"><el-form-item label="需求日期" prop="requestDate"><el-date-picker v-model="form.requestDate" type="date" value-format="YYYY-MM-DD HH:mm:ss" placeholder="请选择" style="width:100%" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-row><el-col :span="12"><el-form-item label="客户订单号"><el-input v-model="form.clientOrderCode" placeholder="客户PO号" :disabled="optType==='view'" /></el-form-item></el-col><el-col :span="12"><el-form-item label="订单类型"><el-select v-model="form.orderType" style="width:100%" :disabled="optType==='view'"><el-option v-for="d in salOrderTypeOptions" :key="d.dictValue" :label="d.dictLabel" :value="d.dictValue" /></el-select></el-form-item></el-col></el-row>
        <el-row><el-col :span="12"><el-form-item label="产品尺寸"><el-input v-model="form.productSize" placeholder="如254*127*330mm" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-row><el-col :span="24"><el-form-item label="印刷要求"><el-input v-model="form.printingReq" placeholder="如1色满版黑印刷" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-row><el-col :span="24"><el-form-item label="包装要求"><el-input v-model="form.packageReq" placeholder="如250个/箱,贴唛头" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-row><el-col :span="24"><el-form-item label="发货要求"><el-input v-model="form.shippingReq" placeholder="如分批发货、指定物流" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-row><el-col :span="24"><el-form-item label="工艺流程"><el-input v-model="form.processFlow" type="textarea" :rows="2" placeholder="如 印刷→覆膜→制袋→检验" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-row><el-col :span="24"><el-form-item label="产品图片"><image-upload v-model="form.productImage" :limit="1" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-row><el-col :span="24"><el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" :disabled="optType==='view'" /></el-form-item></el-col></el-row>
        <el-divider content-position="left">产品属性（分类驱动）</el-divider>
        <ExtAttrForm ref="extAttrFormRef" :schema="effAttrSchema" v-model="form.lineAttrs" :readonly="optType==='view'" scope="PRODUCT" />
        <el-divider content-position="left">生产属性（流转单）</el-divider>
        <ExtAttrForm :schema="effAttrSchema" v-model="form.lineAttrs" :readonly="optType==='view'" scope="PRODUCTION" />
      </el-form>

      <!-- Step 2: 工序明细（按工序分组显示BOM + 参数） -->
      <div v-show="step===2 || optType==='view'" v-if="form.workorderId || optType==='add'">
        <el-alert title="从工艺路线加载，可按工单调整物料或参数" type="info" :closable="false" show-icon style="margin-bottom:12px" />
        <el-row class="mb8" v-if="optType!=='view'" :gutter="10">
          <el-col :span="12">
            <span style="margin-right:8px;font-size:13px">BOM调整原因</span>
            <el-input v-model="form.bomChangeReason" size="small" style="width:calc(100% - 100px)" placeholder="修改 BOM 数量时必填，用于变更留痕" />
          </el-col>
        </el-row>

        <el-empty v-if="processGroupList.length===0" description="暂无工序数据，请先选择工艺路线" :image-size="80" />

        <el-row class="mb8" v-if="optType!=='view'">
          <el-col :span="1.5"><el-button type="success" plain icon="Plus" size="small" @click="showProcessSelector=true">添加工序</el-button></el-col>
        </el-row>
        <el-collapse v-if="processGroupList.length>0" v-model="activeProcesses">
          <el-collapse-item v-for="(proc, idx) in processGroupList" :key="proc._key" :name="proc._key">
            <template #title>
              <span style="font-weight:bold;font-size:14px">{{ proc.processName || '未分配工序' }}</span>
              <el-tag size="small" style="margin-left:10px">{{ proc.bomItems.length }} 物料</el-tag>
              <el-tag size="small" type="warning" style="margin-left:4px">{{ proc.paramItems.length }} 参数</el-tag>
              <span style="margin-left:auto" v-if="optType!=='view'">
                <el-button link type="primary" size="small" icon="Top" @click.stop="moveRouteProcess(idx, -1)" :disabled="idx===0" title="上移" />
                <el-button link type="primary" size="small" icon="Bottom" @click.stop="moveRouteProcess(idx, 1)" :disabled="idx===processGroupList.length-1" title="下移" />
                <el-button link type="danger" size="small" icon="Delete" @click.stop="removeRouteProcess(proc.processId)" title="移除此工序" />
              </span>
            </template>

            <!-- BOM 物料清单 -->
            <el-divider content-position="left">BOM 物料清单</el-divider>
            <el-row class="mb8" v-if="optType!=='view'">
              <el-col :span="1.5"><el-button type="primary" plain icon="Plus" size="small" @click="handleAddBom(proc.processId)">新增物料行</el-button></el-col>
            </el-row>
            <el-table :data="proc.bomItems" size="small" v-if="proc.bomItems.length>0">
              <el-table-column label="物料编码" align="center" prop="itemCode" width="120"  :show-overflow-tooltip="true" />
              <el-table-column label="物料名称" align="center" prop="itemName"  :show-overflow-tooltip="true" />
              <el-table-column label="类型" align="center" width="80"><template #default="scope">{{ itemOrProductMap[scope.row.itemOrProduct] || scope.row.itemOrProduct || '-' }}</template></el-table-column>
              <el-table-column label="单位用量" align="center" prop="quantity" width="100"><template #default="scope"><el-input-number v-if="optType!=='view'" v-model="scope.row.quantity" :min="0" :precision="4" size="small" controls-position="right" style="width:90px" /><span v-else>{{ scope.row.quantity }}</span></template></el-table-column>
              <el-table-column label="预计总用量" align="center" width="110"><template #default="scope">{{ (scope.row.quantity * (form.quantity||1)).toFixed(2) }} {{ scope.row.unitName }}</template></el-table-column>
              <el-table-column label="操作" align="center" width="80" v-if="optType!=='view'" class-name="small-padding fixed-width"><template #default="scope"><el-tooltip content="编辑" placement="top"><el-button link type="primary" icon="Edit" @click="handleEditBom(scope.row)"></el-button></el-tooltip><el-tooltip content="删除" placement="top"><el-button link type="primary" icon="Delete" @click="handleDelBom(scope.row)"></el-button></el-tooltip></template></el-table-column>
            </el-table>
            <el-empty v-else description="暂无物料" :image-size="40" />

            <!-- 工序参数 -->
            <el-divider content-position="left">工序参数</el-divider>
            <el-table :data="proc.paramItems" size="small" v-if="proc.paramItems.length>0">
              <el-table-column label="参数名称" align="center" prop="_paramName" width="120"  :show-overflow-tooltip="true" />
              <el-table-column label="标准图样" align="center" width="70">
                <template #default="scope">
                  <image-preview v-if="scope.row.imageUrl" :src="scope.row.imageUrl" :width="40" :height="40" />
                  <span v-else style="color: #909399">-</span>
                </template>
              </el-table-column>
              <el-table-column label="标准值" align="center" prop="standardValue" width="120"  :show-overflow-tooltip="true" />
              <el-table-column label="调整值" align="center" prop="adjustedValue" width="120"><template #default="scope"><el-input v-if="optType!=='view'" v-model="scope.row.adjustedValue" size="small" /><span v-else>{{ scope.row.adjustedValue || scope.row.standardValue }}</span></template></el-table-column>
              <el-table-column label="调整原因" align="center" min-width="150"><template #default="scope"><el-input v-if="optType!=='view'" v-model="scope.row.remark" size="small" placeholder="调整原因" /><span v-else>{{ scope.row.remark }}</span></template></el-table-column>
            </el-table>
            <el-empty v-else description="暂无参数" :image-size="40" />
          </el-collapse-item>
        </el-collapse>
      </div>

      <template #footer>
        <div class="dialog-footer" v-if="optType!=='view'">
          <el-button @click="step>1?step--:cancel()" v-if="optType==='add' || optType==='edit'">{{ step===1?'取消':'上一步' }}</el-button>
          <el-button type="primary" @click="nextStep" v-if="step<2&&(optType==='add'||optType==='edit')">下一步</el-button>
          <el-button type="primary" @click="submitForm" v-if="step===2||optType==='edit'">确 定</el-button>
        </div>
        <div class="dialog-footer" v-else><el-button @click="cancel">关 闭</el-button></div>
      </template>
    </el-dialog>

    <!-- SKU变体创建询问弹窗（BOM + 工序参数偏离检测） -->
    <el-dialog title="检测到 BOM/参数偏离标准" v-model="skuDialogOpen" width="750px" append-to-body :close-on-click-modal="false">
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom:16px">
        <template #title>以下物料或工序参数与标准不一致，可能产生新产品变体</template>
      </el-alert>
      <el-table :data="skuDeviationList" size="small" max-height="220">
        <el-table-column label="来源" align="center" width="65"><template #default="s"><el-tag size="small" :type="s.row.source==='BOM'?'':'info'">{{ s.row.source }}</el-tag></template></el-table-column>
        <el-table-column label="名称" align="center" prop="itemName" min-width="120"  :show-overflow-tooltip="true" />
        <el-table-column label="编码" align="center" prop="itemCode" width="120"  :show-overflow-tooltip="true" />
        <el-table-column label="标准值" align="center" width="90"><template #default="s">{{ s.row.standardVal }}<span v-if="s.row.unitName" style="font-size:11px;color:#909399"> {{ s.row.unitName }}</span></template></el-table-column>
        <el-table-column label="实际值" align="center" width="90"><template #default="s">{{ s.row.actualVal }}<span v-if="s.row.unitName" style="font-size:11px;color:#909399"> {{ s.row.unitName }}</span></template></el-table-column>
        <el-table-column label="差异" align="center" width="80"><template #default="s"><el-tag size="small" :type="s.row.diffType">{{ s.row.diffLabel }}</el-tag></template></el-table-column>
      </el-table>
      <p style="margin-top:16px;color:#606266">当前产品：<strong>{{ form.productName }} ({{ form.productCode }})</strong></p>
      <p style="color:#909399;font-size:13px">是否将此定制规格保存为新产品变体（SKU）？</p>
      <el-radio-group v-model="skuChoice" style="margin:12px 0;display:flex;flex-direction:column;gap:8px">
        <el-radio value="yes">
          <span style="font-weight:bold">是，创建新变体</span>
          <span style="color:#909399;font-size:12px;margin-left:8px">下次返单可直接选此变体，无需重新调整 BOM 和参数</span>
        </el-radio>
        <el-radio value="no">
          <span style="font-weight:bold">否，沿用原物料编码 {{ form.productCode }}</span>
          <span style="color:#909399;font-size:12px;margin-left:8px">本次仅做微调，不创建新品种</span>
        </el-radio>
      </el-radio-group>
      <el-row :gutter="12" v-if="skuChoice==='yes'" style="margin-top:12px">
        <el-col :span="12"><el-form-item label="变体编码"><el-input v-model="skuCode" placeholder="如 ZD-01-V1" /></el-form-item></el-col>
        <el-col :span="12"><el-form-item label="变体名称"><el-input v-model="skuName" placeholder="如 奔趣纸袋-彩印红绳" /></el-form-item></el-col>
      </el-row>
      <template #footer>
        <el-button type="primary" @click="confirmSkuDialog" :disabled="skuChoice==='yes' && (!skuCode || !skuName)">确认，继续</el-button>
        <el-button @click="cancelSkuDialog">取消</el-button>
      </template>
    </el-dialog>

    <!-- BOM物料编辑弹窗 -->
    <el-dialog :title="bomEditTitle" v-model="bomEditOpen" width="500px" append-to-body>
      <el-form ref="bomEditForm" :model="bomEditForm" label-width="100px">
        <el-form-item label="所属工序"><el-select v-model="bomEditForm._processId" style="width:100%" placeholder="请选择"><el-option label="产品级原料（不指定工序）" :value="null" /><el-option v-for="p in (routeProcesses.length ? routeProcesses : processOptions)" :key="p.processId" :label="p.processName" :value="p.processId" /></el-select></el-form-item>
        <el-form-item label="物料"><el-row :gutter="8"><el-col :span="18"><el-input v-model="bomEditForm.itemName" placeholder="请选择物料" disabled /></el-col><el-col :span="6"><el-button type="primary" icon="Search" size="small" @click="$refs.bomItemSelectRef.open()">选择</el-button></el-col></el-row></el-form-item>
        <el-form-item label="物料类型"><el-select v-model="bomEditForm.itemOrProduct" style="width:100%"><el-option label="原料" value="RAW" /><el-option label="半成品" value="SEMI" /><el-option label="成品" value="FINISHED" /><el-option label="辅料" value="AUXILIARY" /><el-option label="包材" value="PACK" /></el-select></el-form-item>
        <el-form-item label="用量方式"><el-select v-model="bomEditForm.quantityMode" style="width:100%"><el-option label="按件用量（×工单数量）" value="PER_UNIT" /><el-option label="整单总量（直接填写）" value="TOTAL" /></el-select></el-form-item>
        <el-form-item v-if="bomEditForm.quantityMode==='TOTAL'" label="整单总用量"><el-input-number v-model="bomEditForm.totalQuantity" :min="0" :precision="4" style="width:100%" /></el-form-item>
        <el-form-item v-else label="单位用量"><el-input-number v-model="bomEditForm.quantity" :min="0" :precision="4" style="width:100%" /></el-form-item>
        <el-form-item label="计量单位"><el-input v-model="bomEditForm.unitOfMeasure" placeholder="如 TON / 卷，需与物料单位匹配" /></el-form-item>
        <el-form-item label="损耗率"><el-input-number v-model="bomEditForm.scrapRate" :min="0" :max="1" :precision="4" :step="0.01" style="width:100%" /><span style="margin-left:8px;color:#909399;font-size:12px">0.05=5%</span></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="confirmBomEdit">确 定</el-button><el-button @click="bomEditOpen=false">取 消</el-button></template>
    </el-dialog>


    <!-- 工单齐套看板 → 触发采购单/领料单/退料单/入库单 -->
    <KitDashboard v-model="kitDashboardOpen" :workorderId="kitWorkorderId" @refresh="getList" />

    <!-- 开工检查流程弹窗 -->
    <el-dialog :title="'开工检查 — ' + startCheckWorkorderName" v-model="startCheckOpen" width="850px" append-to-body @close="startCheckOpen=false" :close-on-click-modal="false">
      <!-- 步骤条 -->
      <el-steps :active="startCheckActiveStep" finish-status="success" align-center style="margin-bottom:20px">
        <el-step v-for="(s, i) in startCheckSteps" :key="i" :title="s.name" :status="stepIconStatus(s.status)" />
      </el-steps>

      <!-- 加载提示 -->
      <div v-if="startCheckRunning" style="text-align:center;padding:30px">
        <i class="el-icon-loading" style="font-size:36px;color:#409EFF" />
        <p style="margin-top:12px;color:#909399;font-size:14px">正在执行开工检查，请稍候...</p>
      </div>

      <!-- 当前步骤结果 -->
      <div v-if="!startCheckRunning && startCheckActiveStep < 4">
        <div v-for="(s, i) in startCheckSteps" :key="i">
          <div v-if="i === startCheckActiveStep || s.status === 'error' || s.status === 'success' || s.status === 'warning'">
            <el-alert :title="s.message" :type="s.status==='success'?'success':(s.status==='error'?'error':(s.status==='warning'?'warning':'info'))" :closable="false" show-icon style="margin-bottom:12px" />

            <!-- Step 1: 物料齐套明细 -->
            <el-table v-if="i===0 && s.details && s.details.length>0" :data="s.details" size="small" max-height="300">
              <el-table-column label="物料编码" align="center" prop="itemCode" width="120"  :show-overflow-tooltip="true" />
              <el-table-column label="物料名称" align="center" prop="itemName" :show-overflow-tooltip="true" />
              <el-table-column label="需求数量" align="center" width="100"><template #default="scope">{{ scope.row.requiredQty }} {{ scope.row.unitName }}</template></el-table-column>
              <el-table-column label="可用库存" align="center" width="100"><template #default="scope">{{ scope.row.availableQty }} {{ scope.row.unitName }}</template></el-table-column>
              <el-table-column label="状态" align="center" width="80"><template #default="scope"><el-tag :type="scope.row.sufficient ? 'success' : 'danger'" size="small">{{ scope.row.sufficient ? '充足' : '缺料' }}</el-tag></template></el-table-column>
              <el-table-column label="缺口" align="center" width="100"><template #default="scope"><span :style="{color:scope.row.sufficient?'#67C23A':'#F56C6C'}">{{ scope.row.shortageQty }} {{ scope.row.unitName }}</span></template></el-table-column>
            </el-table>

            <!-- Step 2: 逐道工序执行方式（厂内机台 / 外协厂商 / 未排产） -->
            <el-table v-if="i===1 && s.details && s.details.length>0" :data="s.details" size="small" max-height="300">
              <el-table-column label="序号" align="center" prop="orderNum" width="60"  :show-overflow-tooltip="true" />
              <el-table-column label="工序名称" align="center" prop="processName" :show-overflow-tooltip="true" />
              <el-table-column label="执行方式" align="center" width="90">
                <template #default="scope">
                  <el-tag :type="scope.row.execType === 'OUTSOURCE' ? 'warning' : (scope.row.execType === 'INHOUSE' ? 'primary' : 'danger')" size="small">
                    {{ scope.row.execTypeName || '-' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="机台 / 外协厂商" align="center" :show-overflow-tooltip="true">
                <template #default="scope">
                  <span v-if="scope.row.execType === 'OUTSOURCE'">{{ scope.row.resourceName || '-' }}</span>
                  <span v-else-if="scope.row.assigned">{{ scope.row.resourceName || '-' }}</span>
                  <span v-else style="color:#F56C6C">{{ scope.row.resourceName || '待指派机台' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="负责人" align="center" width="90">
                <template #default="scope">
                  <el-tag v-if="scope.row.leaderAssigned" type="success" size="small">已指定</el-tag>
                  <!-- 外协 VENDOR 任务无内部负责人指派入口，不标红 -->
                  <span v-else-if="scope.row.execType === 'OUTSOURCE'" style="color:#909399">—</span>
                  <el-tag v-else type="danger" size="small">待指派</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="状态" align="center" width="100">
                <template #default="scope">
                  <el-tag v-if="scope.row.assigned" type="success" size="small">
                    {{ scope.row.execType === 'OUTSOURCE' ? '外协加工' : '已派机台' }}
                  </el-tag>
                  <el-tag v-else type="danger" size="small">
                    {{ scope.row.execType === 'UNSCHEDULED' ? '未排产' : '待指派机台' }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>

            <!-- Step 3: 生成的领料单/外协领料单列表 -->
            <el-table v-if="i===2 && s.details && s.details.length>0" :data="s.details" size="small">
              <el-table-column label="类型" align="center" width="80">
                <template #default="scope">
                  <el-tag :type="scope.row.docType === 'OUTSOURCE' ? 'warning' : 'success'" size="small">
                    {{ scope.row.docType === 'OUTSOURCE' ? '外协' : '厂内' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="单据编码" align="center" width="180">
                <template #default="scope">{{ scope.row.issueCode || scope.row.orderCode || '-' }}</template>
              </el-table-column>
              <el-table-column label="工序名称" align="center" prop="processName" width="130"  :show-overflow-tooltip="true" />
              <el-table-column label="外协厂商" align="center" prop="vendorName" width="120" :show-overflow-tooltip="true">
                <template #default="scope">{{ scope.row.vendorName || '-' }}</template>
              </el-table-column>
              <el-table-column label="物料行数" align="center" prop="lineCount" width="90"  :show-overflow-tooltip="true" />
              <el-table-column label="关联排产任务" align="center" prop="taskId" width="120" :show-overflow-tooltip="true">
                <template #default="scope">{{ scope.row.taskId || '-' }}</template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </div>

      <template #footer>
        <el-button v-if="isScheduleHardBlock()" type="danger" @click="goAssignMachine">{{ hardBlockButtonText() }}</el-button>
        <el-button v-if="canOverrideStart()" v-hasPermi="['mes:pro:workorder:override']" type="warning" @click="handleOverrideStart">豁免开工</el-button>
        <el-button type="primary" @click="startCheckOpen=false">{{ startCheckAllPassed ? '完 成' : '关 闭' }}</el-button>
      </template>
    </el-dialog>

    <ItemSelect ref="itemSelectRef" @onSelected="onProductSelected" />
    <ItemSelect ref="bomItemSelectRef" @onSelected="onBomItemSelected" />

    <!-- 添加工序选择弹窗 -->
    <el-dialog title="添加工序" v-model="showProcessSelector" width="600px" append-to-body>
      <el-table :data="availableProcesses" highlight-current-row @row-dblclick="addRouteProcessByRow">
        <el-table-column label="工序编码" prop="processCode" width="130"  :show-overflow-tooltip="true" />
        <el-table-column label="工序名称" prop="processName"  :show-overflow-tooltip="true" />
      </el-table>
      <template #footer><el-button type="primary" @click="showProcessSelector=false">关 闭</el-button></template>
    </el-dialog>
  </div>
</template>

<script>
import { listWorkorder, getWorkorderDetail, delWorkorder, createWorkorderWithBom, updateWorkorderWithBom, startWorkorderWithCheck, checkDeviation, cancelWorkorder } from '@/api/mes/pro/workorder'
import { listRouteProduct } from '@/api/mes/pro/routeproduct'
import { listRouteProcessByRouteId } from '@/api/mes/pro/routeprocess'
import { listRoute } from '@/api/mes/pro/proroute'
import { genSerialCode } from '@/api/mes/sys/autocoderule'
import ItemSelect from '@/components/itemSelect/single.vue'
import WorkstationSelect from '@/components/workstationSelect/single.vue'
import ExtAttrForm from '@/components/ExtAttrForm/index.vue'
import KitDashboard from './KitDashboard.vue'
import FlowSheetDialog from './FlowSheetDialog.vue'
import { listAllProcess } from '@/api/mes/pro/process'
import { listUserOptions } from '@/api/system/user'
import { getItem } from '@/api/mes/md/item'
import { getEffAttrSchema } from '@/api/mes/md/attr'
import { openExceptionState, openExceptionByWorkorder } from '@/api/mes/pro/exception'
import { checkPermi } from '@/utils/permission'
import { getDicts } from '@/api/system/dict/data'

// 原始字典接口返回 dictLabel/dictValue，dict-tag 需要 label/value/elTagType/elTagClass
function toDictOptions(rows) {
  return (rows || []).map(d => ({ label: d.dictLabel, value: d.dictValue, elTagType: d.listClass, elTagClass: d.cssClass }))
}

export default {
  name: 'Workorder',
  components: { ItemSelect, WorkstationSelect, ExtAttrForm, KitDashboard, FlowSheetDialog },
  data() {
    return {
      autoGenFlag: false, optType: undefined, step: 1, prorouteId: null,
      loading: true, ids: [], multiple: true, showSearch: true, total: 0,
      workorderList: [], routeOptions: [], bomList: [], paramList: [], processOptions: [], routeProcesses: [], bomBaseline: {},
      ownerOptions: [], ownerLoading: false,
      activeProcesses: [], showProcessSelector: false,
      title: '', open: false,
      bomEditOpen: false, bomEditTitle: '', bomEditForm: {},
      // 工单齐套看板
      kitDashboardOpen: false, kitWorkorderId: null,
      // 生产流转单
      flowSheetOpen: false, flowSheetWorkorderId: null,
      // 开工检查流程
      startCheckOpen: false, startCheckWorkorderId: null, startCheckWorkorderName: '',
      startCheckSteps: [
        { name: '物料齐套检查', status: 'wait', message: '', details: [] },
        { name: '排产检查', status: 'wait', message: '', details: [] },
        { name: '生成领料单', status: 'wait', message: '', details: [] },
        { name: '确认开工', status: 'wait', message: '', details: [] },
      ],
      startCheckRunning: false, startCheckAllPassed: false, startCheckActiveStep: 0,
      statusMap: { PREPARE: '待生产', PRODUCING: '生产中', COMPLETED: '已完成', CANCEL: '已取消', CLOSED: '已关闭' },
      // 销售订单类型字典(mes_sal_order_type)
      salOrderTypeOptions: [],
      statusColor: { PREPARE: '#E6A23C', PRODUCING: '#409EFF', COMPLETED: '#67C23A', CANCEL: '#909399', CLOSED: '#909399' },
      itemOrProductMap: { RAW: '原料', SEMI: '半成品', FINISHED: '成品', AUXILIARY: '辅料', PACK: '包材' },
      // SKU变体对话框
      skuDialogOpen: false, skuChoice: '', skuCode: '', skuName: '', skuDeviationList: [],
      queryParams: { pageNum: 1, pageSize: 10, workorderCode: null, productName: null, status: null },
      effAttrSchema: [],
      form: {},
      // E5：工单未关闭异常角标（列表批量态）与查看弹窗明细
      openStateMap: {},
      openExceptions: [],
      // 「异常N」点击查看：该工单异常单明细
      exceptionDialogOpen: false,
      exceptionDialogCode: '',
      exceptionDialogList: [],
      exceptionTypeOptions: [],
      exceptionStatusOptions: [],
      // 查看弹窗异常请求序号：连看 A/B 工单时丢弃 A 的晚到响应，防串显
      viewExceptionSeq: 0,
      rules: {
        workorderCode: [{ required: true, message: '编码不能为空', trigger: 'blur' }],
        workorderName: [{ required: true, message: '名称不能为空', trigger: 'blur' }],
        productId: [{ required: true, message: '请选择产品', trigger: 'change' }],
        ownerId: [{ required: true, message: '请选择工单负责人', trigger: 'change' }],
        quantity: [{ required: true, message: '数量不能为空', trigger: 'blur' }],
      },
    }
  },
  computed: {
    productDisplayName() { const f=this.form; return f.productName? `${f.productName} (${f.productCode||''})` : '' },
    /** 可选工序 = 全部工序 - 已在路线中的工序 */
    availableProcesses() {
      const inRoute = new Set(this.routeProcesses.map(p=>p.processId))
      return (this.processOptions||[]).filter(p=>!inRoute.has(p.processId))
    },
    processGroupList() {
      const map = {}
      const ensure = (pid, pname) => {
        const key = pid || '__none__'
        if (!map[key]) map[key] = { _key: key, processId: pid, processName: pname || '未分配工序', bomItems: [], paramItems: [] }
        return map[key]
      }
      // 以工艺路线工序为骨架，BOM/参数只能挂到路线内的工序上
      const routePids = new Set(this.routeProcesses.map(p => p.processId))
      this.routeProcesses.forEach(p => {
        ensure(p.processId, p.processName)
      })
      // 附着 BOM（工序行挂路线内工序；无工序行 = 产品级原料/辅料）
      this.bomList.forEach(b => {
        const pid = b.processId || b._processId
        if (!pid) {
          ensure(null, '产品级原料').bomItems.push(b)
        } else if (routePids.has(pid)) {
          ensure(pid, b.processName || b._processName || this.getProcessName(pid)).bomItems.push(b)
        }
      })
      // 附着参数（只挂路线内工序）
      this.paramList.forEach(p => {
        const pid = p.processId
        if (routePids.has(pid)) {
          ensure(pid, p._processName || p.processName || this.getProcessName(pid)).paramItems.push(p)
        }
      })
      // 按路线工序的 order_num 排序
      const orderMap = {}
      this.routeProcesses.forEach(p => { orderMap[p.processId] = p.orderNum || 99 })
      return Object.values(map).sort((a, b) => (orderMap[a.processId] || 99) - (orderMap[b.processId] || 99))
    },
  },
  created() { this.getList(); listAllProcess().then(r=>{ this.processOptions=r.data||[] }); getDicts('mes_sal_order_type').then(r => { this.salOrderTypeOptions = r.data || [] }); getDicts('mes_pro_exception_type').then(r => { this.exceptionTypeOptions = toDictOptions(r.data) }); getDicts('mes_pro_exception_status').then(r => { this.exceptionStatusOptions = toDictOptions(r.data) }) },
  methods: {
    getList() {
      this.loading=true
      listWorkorder({ ...this.queryParams, includeProgress: true }).then(r=>{
        this.workorderList=r.rows; this.total=r.total
        this.loadExceptionState(r.rows || [])
      }).catch(()=>{}).finally(()=>{ this.loading=false })
    },
    // 列表异常角标：按 100 分批（后端 openState 单次上限 100），无权限静默跳过
    loadExceptionState(rows) {
      this.openStateMap = {}
      if (!checkPermi(['mes:pro:exception:list'])) return
      const ids = rows.map(r => r.workorderId)
      const batches = []
      for (let i = 0; i < ids.length; i += 100) batches.push(ids.slice(i, i + 100))
      Promise.all(batches.map(b => openExceptionState(b)))
        .then(results => { Object.assign(this.openStateMap, ...results.map(r => r.data || {})) })
        .catch(() => { this.openStateMap = {} })
    },
    goExceptionDetail(ex) {
      this.$router.push({ path: '/mes/pro/exception_detail', query: { exceptionId: ex.exceptionId } })
    },
    /** 列表「异常N」角标：查看该工单的未关闭异常单 */
    showExceptions(row) {
      if (!checkPermi(['mes:pro:exception:query'])) return
      this.exceptionDialogCode = row.workorderCode
      this.exceptionDialogList = []
      this.exceptionDialogOpen = true
      openExceptionByWorkorder(row.workorderId).then(r => {
        this.exceptionDialogList = r.data || []
      }).catch(() => { this.exceptionDialogList = [] })
    },
    formatRemaining(min) { if (min == null || min <= 0) return '—'; return min >= 60 ? (Math.round(min/60*10)/10) + 'h' : min + 'm'; },
    firstUndone(steps) { const i = (steps || []).findIndex(s => !s.done); return i < 0 ? -1 : i; },
    stepPct(s) {
      // 工序已完工（无活跃任务）直接按 100%，避免外协工序产出单位与计划单位不一致时显示 0%
      if (s.done) return 100;
      const q = Number(s.quantity) || 0, p = Number(s.quantityProduced) || 0;
      if (q <= 0) return 0;
      return Math.max(0, Math.min(100, Math.round(p / q * 100)));
    },
    stepTip(row, s, i) {
      const pct = this.stepPct(s);
      const q = s.quantity == null ? '—' : Number(s.quantity);
      // 已完工工序产量按计划量展示，避免外协工序（单位不同）显示 0/10000 却 100%
      const p = s.done && s.quantity != null ? Number(s.quantity)
        : (s.quantityProduced == null ? 0 : Number(s.quantityProduced));
      let state;
      if (pct >= 100) state = '已完成';
      else if (row.status === 'PRODUCING' && i === this.firstUndone(row.steps)) state = '进行中';
      else state = '未开始';
      return s.processName + '（' + state + '） ' + p + '/' + q + ' · ' + pct + '%';
    },
    // 工序进度 chip 状态样式：已完成/进行中/未开始
    stepChipClass(row, s, i) {
      const pct = this.stepPct(s)
      if (pct >= 100) return 'chip-done'
      if (row.status === 'PRODUCING' && i === this.firstUndone(row.steps)) return 'chip-current'
      return 'chip-pending'
    },
    // 打开工单详情看板页
    goWorkorderBoard(row) {
      this.$router.push({ path: '/mes/pro/workorder_board', query: { workorderId: row.workorderId } })
    },
    cancel() { this.open=false; this.reset() },
    reset() { this.form={ workorderId:null, workorderCode:null, workorderName:null, workorderType:'SELF', orderSource:'MANUAL', productId:null, productCode:null, productName:null, productSpc:null, unitOfMeasure:'PCS', unitName:'个', quantity:1, status:'PREPARE', clientOrderCode:null, orderType:'STANDARD', productSize:null, printingReq:null, packageReq:null, shippingReq:null, processFlow:null, productImage:null, lineAttrs:{}, requestDate:null, remark:null, ownerId:null, ownerName:null }; this.effAttrSchema=[]; this.autoGenFlag=false; this.step=1; this.prorouteId=null; this.bomList=[]; this.paramList=[]; this.routeProcesses=[]; this.routeOptions=[]; this.showProcessSelector=false; this.ownerOptions=[]; this.ownerLoading=false },
    handleQuery() { this.queryParams.pageNum=1; this.getList() },
    resetQuery() { this.$refs.queryForm?.resetFields(); this.handleQuery() },
    handleSelectionChange(sel) { this.ids=sel.map(i=>i.workorderId); this.multiple=!sel.length },
    handleAdd() { this.$router.push({ path: '/mes/pro/workorder_edit', query: { mode: 'add' } }) },
    // 查看：跳转独立开单页（只读）
    handleView(row) {
      this.$router.push({ path: '/mes/pro/workorder_edit', query: { workorderId: row.workorderId, mode: 'view' } })
    },
    // 修改：跳转独立开单页（非待生产仅可查看）
    handleUpdate(row) {
      const id = row.workorderId || this.ids[0]
      const m = row.status === 'PREPARE' ? 'edit' : 'view'
      this.$router.push({ path: '/mes/pro/workorder_edit', query: { workorderId: id, mode: m } })
    },
    // 复制工单：以当前工单为模板新建，微调后保存为新工单
    handleCopy(row) {
      this.$router.push({ path: '/mes/pro/workorder_edit', query: { mode: 'copy', sourceWorkorderId: row.workorderId } })
    },
    /** 工单负责人远程搜索（账号/手机号两路并发，按 userId 去重；保留已选回显项） */
    searchOwners(kw) {
      this.ownerLoading = true
      Promise.all([
        listUserOptions({ userName: kw || undefined, status: '0', pageNum: 1, pageSize: 20 }),
        listUserOptions({ phonenumber: kw || undefined, status: '0', pageNum: 1, pageSize: 20 })
      ]).then(([byName, byPhone]) => {
        const rows = [...(byName.rows || []), ...(byPhone.rows || [])]
        const dedup = rows.filter((r, i) => rows.findIndex(x => x.userId === r.userId) === i)
        const keep = this.ownerOptions.filter(o => !dedup.some(r => r.userId === o.userId) && o.__echo)
        this.ownerOptions = [...keep, ...dedup.map(r => ({ ...r, __echo: false }))]
      }).finally(() => { this.ownerLoading = false })
    },
    // 合并查询：一次请求获取工单头+BOM+参数+路线工序+路线选项（后端已全部组装）
    loadDetail(workorderId) {
      return getWorkorderDetail(workorderId).then(r => {
        const { workorder, bomList, paramList, routeProcesses, routeOptions } = r.data
        this.form = workorder
        if (!this.form.lineAttrs) this.form.lineAttrs = {}
        // 负责人快照回显（不必等用户接口返回）
        if (this.form.ownerId && !this.ownerOptions.some(u => u.userId === this.form.ownerId)) {
          this.ownerOptions = [{ userId: this.form.ownerId, userName: '', nickName: this.form.ownerName || String(this.form.ownerId), __echo: true }, ...this.ownerOptions]
        }
        this.bomList = (bomList || []).map(b => ({ ...b, _processId: b.processId, _processName: b.processName }))
        // BOM 基线快照：编辑保存时用于判断是否发生数量调整
        this.bomBaseline = {}
        this.bomList.forEach(b => { this.bomBaseline[(b.processId || 0) + ':' + b.itemId] = Number(b.quantity || 0) })
        this.paramList = paramList || []   // 后端已富化
        this.routeProcesses = routeProcesses || []
        this.routeOptions = routeOptions || []
        this.prorouteId = workorder.routeProductId
        // 按产品分类拉取扩展属性 schema（含继承）
        this.loadEffSchemaByProduct(workorder.productId)
        return r.data
      })
    },
    /** 按物料 id 拉取分类的有效属性 schema */
    loadEffSchemaByProduct(productId) {
      this.effAttrSchema = []
      if (!productId) return
      getItem(productId).then(r => {
        const item = r.data
        if (item && item.itemTypeId) {
          getEffAttrSchema(item.itemTypeId).then(s => { this.effAttrSchema = s.data || [] })
        }
      })
    },
    handleAutoGenChange(f) {
      if (f) {
        genSerialCode('WORKORDER_NO').then(r => { this.form.workorderCode = r.data })
      } else {
        this.form.workorderCode = null
      }
    },
    // Product selection
    onProductSelected(row) {
      this.form.productId=row.itemId; this.form.productCode=row.itemCode; this.form.productName=row.itemName
      this.form.productSpc=row.specification; this.form.unitOfMeasure=row.unitOfMeasure; this.form.unitName=row.unitName
      // 产品主图作为流转单产品图片兜底
      if (!this.form.productImage && row.imageUrl) this.form.productImage = row.imageUrl
      this.prorouteId=null; this.routeOptions=[]
      // 按所选产品的分类拉取扩展属性 schema
      this.loadEffSchemaByProduct(row.itemId)
      // Load route products for this item, then enrich with route names
      listRouteProduct({ itemId: row.itemId, pageSize: 100 }).then(r=>{
        if(r.rows&&r.rows.length>0){
          const rows = r.rows
          // 批量加载路线名，用于下拉区分同产品不同路线
          listRoute({ pageSize: 1000 }).then(routeRes => {
            const routeMap = {}
            ;(routeRes.rows || []).forEach(rt => { routeMap[rt.routeId] = rt.routeName || rt.routeCode || '路线#' + rt.routeId })
            this.routeOptions = rows.map(rp => ({ ...rp, _routeName: routeMap[rp.routeId] || '路线#' + rp.routeId }))
          })
        }
      })
    },
    onRouteChange(recordId) {
      const rp = this.routeOptions.find(r=>r.recordId===recordId)
      if(!rp) return
      // 加载路线工序（编辑和新增都需要，用于 Step 2 的 accordion 骨架）
      listRouteProcessByRouteId(rp.routeId).then(res=>{
        this.routeProcesses = res.data||[]
        const routePids = new Set(this.routeProcesses.map(p=>p.processId))

        // 新增模式：从工艺路线模板加载 BOM 和参数
        if (this.optType === 'add') {
          import('@/api/mes/pro/routeproductbom').then(m=>{
            m.listRouteProductBomByRouteId(rp.routeId).then(r=>{
              this.bomList = (r.data||[]).filter(b=>b.productId===rp.itemId && routePids.has(b.processId)).map(b=>({...b, _processId:b.processId, _processName:this.getProcessName(b.processId), bomSource:'PROCESS', quantityMode:'PER_UNIT'}))
              // 自动合并产品BOM（产品级原料/辅料，不绑定工序）
              import('@/api/mes/md/bom').then(bm=>{
                bm.listBom({ itemId: rp.itemId, pageSize: 999 }).then(pr=>{
                  const existing = new Set(this.bomList.map(x=>x.itemId))
                  const productRows = (pr.rows||[]).filter(pb=>!existing.has(pb.bomItemId)).map(pb=>({
                    processId: null, processName: '产品级原料', bomSource: 'PRODUCT', quantityMode: 'PER_UNIT',
                    itemId: pb.bomItemId, itemCode: pb.bomItemCode, itemName: pb.bomItemName,
                    unitOfMeasure: pb.unitOfMeasure, quantity: pb.quantity, scrapRate: pb.scrapRate || 0
                  }))
                  this.bomList = [...this.bomList, ...productRows]
                })
              })
            })
          })
          import('@/api/mes/pro/routeprocessparam').then(m=>{
            m.listRouteProcessParamByRouteProductId(recordId).then(r=>{
              const l2Params = r.data || []
              import('@/api/mes/pro/paramtemplate').then(tm=>{
                tm.listParamTemplate({ pageSize: 1000 }).then(tmplRes => {
                  const allTemplates = tmplRes.rows || []
                  const routeTemplates = allTemplates.filter(t=>routePids.has(t.processId))
                  const templateMap = {}
                  allTemplates.forEach(t => { templateMap[t.templateId] = t })
                  const genParams = (l2Params.length > 0)
                    ? l2Params.map(p => {
                        const tmpl = templateMap[p.templateId] || {}
                        const stdVal = p.paramValue || tmpl.defaultValue || ''
                        return { ...p, _processName: this.getProcessName(p.processId), _paramName: tmpl.paramName || '', standardValue: stdVal, adjustedValue: '', paramName: tmpl.paramName || '', imageUrl: tmpl.imageUrl || '' }
                      })
                    : routeTemplates.map(t => ({
                        routeProductId: recordId, processId: t.processId, templateId: t.templateId,
                        _processName: this.getProcessName(t.processId), _paramName: t.paramName || '',
                        standardValue: t.defaultValue || '', adjustedValue: '', paramName: t.paramName || '', imageUrl: t.imageUrl || '',
                      }))
                  // 合并已有 recordId
                  if (this.paramList.length > 0) {
                    const oldMap = {}; this.paramList.forEach(p => { if (p.recordId) oldMap[p.templateId] = p.recordId })
                    genParams.forEach(p => { if (oldMap[p.templateId]) p.recordId = oldMap[p.templateId] })
                  }
                  this.paramList = genParams
                })
              })
            })
          })
        }
        // 编辑/查看：BOM/参数已由 loadDetail 加载，processGroupList 自动按路线工序过滤显示
      })
    },
    getProcessName(pid) { const p=this.processOptions.find(i=>i.processId===pid) || this.routeProcesses.find(i=>i.processId===pid); return p?p.processName:pid },
    // BOM CRUD
    handleAddBom(processId) { this._bomEditIdx=-1; const proc=this.processGroupList.find(p=>p.processId===processId); this.bomEditForm={ _processId:processId||null, _processName:proc?proc.processName:'', itemId:null, itemCode:null, itemName:null, itemOrProduct:'RAW', quantity:0, unitOfMeasure:null, unitName:null, quantityMode:'PER_UNIT', totalQuantity:null, scrapRate:0 }; this.bomEditTitle='新增物料行'; this.bomEditOpen=true },
    handleEditBom(row) { this._bomEditIdx=this.bomList.indexOf(row); this.bomEditForm={...row}; this.bomEditTitle='编辑物料行'; this.bomEditOpen=true },
    handleDelBom(row) { const idx=this.bomList.indexOf(row); if(idx>=0) this.bomList.splice(idx,1) },
    // ── 工序管理：增加/删除/排序 ──
    addRouteProcessByRow(row) {
      if (!row || !row.processId) return
      if (this.routeProcesses.find(p => p.processId === row.processId)) return
      this.routeProcesses.push({ processId: row.processId, processName: row.processName, processCode: row.processCode, orderNum: this.routeProcesses.length + 1 })
      this.showProcessSelector = false
    },
    removeRouteProcess(processId) {
      this.routeProcesses = this.routeProcesses.filter(p => p.processId !== processId)
      // 同时移除该工序下的 BOM 和参数
      this.bomList = this.bomList.filter(b => (b.processId||b._processId) !== processId)
      this.paramList = this.paramList.filter(p => p.processId !== processId)
    },
    moveRouteProcess(idx, direction) {
      const arr = this.routeProcesses
      const newIdx = idx + direction
      if (newIdx < 0 || newIdx >= arr.length) return
      const item = arr.splice(idx, 1)[0]
      arr.splice(newIdx, 0, item)
      // 更新 orderNum
      arr.forEach((p, i) => { p.orderNum = i + 1 })
    },
    onBomItemSelected(row) { this.bomEditForm.itemId=row.itemId; this.bomEditForm.itemCode=row.itemCode; this.bomEditForm.itemName=row.itemName; this.bomEditForm.unitOfMeasure=row.unitOfMeasure; this.bomEditForm.unitName=row.unitName; this.bomEditForm.unit2=row.unit2||null; this.bomEditForm.unit2Name=row.unit2Name||null; this.bomEditForm.conversionRate=row.conversionRate||null },
    confirmBomEdit() {
      const f=this.bomEditForm
      // 产品级原料：工序为空
      if (f._processId === -1) f._processId = null
      f.processId = f._processId
      f.processName = f._processId ? this.getProcessName(f._processId) : '产品级原料'
      f.bomSource = f._processId ? 'PROCESS' : 'PRODUCT'
      if (f.quantityMode !== 'TOTAL') { f.totalQuantity = null }
      if(this._bomEditIdx>=0) this.bomList.splice(this._bomEditIdx,1,f); else this.bomList.push({...f})
      this.bomEditOpen=false
    },
    // Step navigation
    async nextStep() {
      if(this.step===1) {
        const valid = await new Promise(resolve => this.$refs.form.validate(resolve))
        if (!valid) return
        // 扩展属性必填校验
        if (this.$refs.extAttrFormRef) {
          try { await this.$refs.extAttrFormRef.validate() }
          catch (e) { this.$modal.msgError(e.message || '扩展属性校验失败'); return }
        }
        if(!this.prorouteId&&!this.form.workorderId){ this.$modal.msgWarning('请选择工艺路线'); return }
        this.step=2
      }
    },
    submitForm() {
      // 编辑态：BOM 数量变化必须填写调整原因
      if (this.optType === 'edit' && this.isBomChanged() && !(this.form.bomChangeReason || '').trim()) {
        this.$modal.msgWarning('BOM 数量已调整，请填写 BOM 调整原因')
        return
      }
      // 两次请求：① 后端偏离检测 → ② 弹窗确认 → ③ 提交
      if (this.optType === 'add' || this.optType === 'edit') {
        const payload = this.buildPayload()
        checkDeviation(payload).then(res => {
          const result = res.data
          if (result.hasDeviation && result.deviations && result.deviations.length > 0) {
            this.skuDeviationList = result.deviations
            this.skuChoice = ''
            // 自动生成递增的变体编码（调用后端 genSerialCode, FIN-BENQU-001-V1 → FIN-BENQU-001-V2...）
            genSerialCode('SKU_CODE', this.form.productCode + '-V').then(r => {
              this.skuCode = (r.data || '').trim()
            })
            this.skuName = ''
            this.skuDialogOpen = true
          } else {
            this.doSubmitForm()
          }
        }).catch((e) => {
          // API 异常时兜底：提示用户后直接提交
          console.error('checkDeviation failed:', e)
          this.$modal.msgWarning('偏离检测服务暂不可用，将直接提交工单')
          this.doSubmitForm()
        })
        return
      }
      this.doSubmitForm()
    },
    /** 构建向后端提交的 payload（BOM + params 标准化） */
    isBomChanged() {
      const base = this.bomBaseline || {}
      return this.bomList.some(b => {
        const key = (b.processId || b._processId || 0) + ':' + b.itemId
        return base[key] !== undefined && Number(base[key]) !== Number(b.quantity || 0)
      })
    },
    buildPayload() {
      return {
        workorder: { ...this.form, routeProductId: this.prorouteId || this.form.routeProductId },
        bomList: this.bomList.map(bom => ({
          processId: bom.processId || bom._processId || null,
          processName: bom.processName || bom._processName || '',
          itemId: bom.itemId, itemCode: bom.itemCode || '', itemName: bom.itemName || '',
          itemSpc: bom.itemSpc || '', unitOfMeasure: bom.unitOfMeasure || '',
          unitName: bom.unitName || '', unit2: bom.unit2 || null, unit2Name: bom.unit2Name || null,
          conversionRate: bom.conversionRate || null,
          itemOrProduct: bom.itemOrProduct || 'RAW',
          quantityMode: bom.quantityMode || 'PER_UNIT',
          bomSource: bom.bomSource || (bom.processId || bom._processId ? 'PROCESS' : 'PRODUCT'),
          scrapRate: bom.scrapRate || 0,
          quantity: bom.quantity || 0,
          // 整单总量仅在 TOTAL 模式下提交，避免切换模式后残留旧值
          totalQuantity: (bom.quantityMode === 'TOTAL') ? bom.totalQuantity : null
        })),
        paramList: this.paramList.map(p => ({
          recordId: p.recordId || null,
          routeProductId: p.routeProductId || null,
          templateId: p.templateId || null,
          standardValue: p.standardValue || '',
          adjustedValue: p.adjustedValue || '',
          remark: p.remark || ''
        }))
      }
    },
    /** SKU对话框——确认 */
    confirmSkuDialog() {
      if (this.skuChoice === 'yes') {
        if (!this.skuCode) { this.$modal.msgWarning('请输入变体编码'); return }
        if (!this.skuName) { this.$modal.msgWarning('请输入变体名称'); return }
      }
      this.skuDialogOpen = false
      if (this.skuChoice === 'yes') {
        this.form.createSkuVariant = true
        this.form.skuCode = this.skuCode
        this.form.skuName = this.skuName
      } else {
        this.form.createSkuVariant = false
      }
      this.doSubmitForm()
    },
    /** SKU对话框——取消（关闭弹窗，回到Step2） */
    cancelSkuDialog() {
      this.skuDialogOpen = false
    },
    /** 实际执行工单提交 */
    doSubmitForm() {
      const payload = this.buildPayload()
      const apiCall = this.optType === 'add'
        ? createWorkorderWithBom(payload)
        : updateWorkorderWithBom(payload)
      apiCall.then(() => {
        this.$modal.msgSuccess((this.optType === 'add' ? '新增' : '修改') + '成功')
        this.open = false; this.getList()
      }).catch(() => {})
    },
    handleDelete(row) {
      const ids=row.workorderId||this.ids.join(',')
      this.$modal.confirm('确认删除工单"'+ids+'"？').then(()=>delWorkorder(ids)).then(()=>{ this.getList(); this.$modal.msgSuccess('删除成功') }).catch(()=>{})
    },
    handleCancel(row) {
      this.$modal.prompt(
        '确认取消工单【' + row.workorderName + '】？请填写取消原因，关联加工单、采购单将一并取消/关闭，取消后不可恢复。',
        '取消生产工单',
        {
          inputPlaceholder: '取消原因（必填）',
          inputValidator: (v) => (v && String(v).trim() ? true : '请填写取消原因')
        }
      ).then(({ value }) => cancelWorkorder(row.workorderId, String(value).trim()))
        .then(() => { this.getList(); this.$modal.msgSuccess('已取消，关联加工单/采购单已一并处理') })
        .catch(() => {})
    },
    // 打开工单齐套看板
    handleCheckMaterial(row) {
      this.kitWorkorderId = row.workorderId
      this.kitDashboardOpen = true
    },
    // 生成生产流转单
    handleFlowSheet(row) {
      this.flowSheetWorkorderId = row.workorderId
      this.flowSheetOpen = true
    },
    // 开工 — 打开分步检查弹窗
    handleStart(row) {
      this.startCheckWorkorderId = row.workorderId
      this.startCheckWorkorderName = row.workorderName
      // 重置步骤状态
      this.startCheckSteps = [
        { name: '物料齐套检查', status: 'wait', message: '', details: [], overridable: false },
        { name: '排产检查', status: 'wait', message: '', details: [], overridable: false },
        { name: '生成领料单', status: 'wait', message: '', details: [], overridable: false },
        { name: '确认开工', status: 'wait', message: '', details: [], overridable: false },
      ]
      this.startCheckRunning = true
      this.startCheckAllPassed = false
      this.startCheckActiveStep = 0
      this.startCheckOpen = true
      // 调用后端一键执行全流程
      startWorkorderWithCheck(row.workorderId).then(r => {
        this.applyStartCheckResult(r.data || [])
      }).catch(() => {
        // 网络异常等
        this.startCheckSteps.forEach(s => { if (s.status === 'wait') s.status = 'error'; s.message = s.message || '执行异常，请稍后重试' })
        this.startCheckActiveStep = 3
      }).finally(() => {
        this.startCheckRunning = false
        if (this.startCheckAllPassed) {
          this.getList()
        }
      })
    },
    // 应用后端四步结果到弹窗（PASS→success / FAIL→error / OVERRIDE→warning / 其他→wait）
    applyStartCheckResult(steps) {
      this.startCheckActiveStep = 0
      const statusMap = { PASS: 'success', FAIL: 'error', OVERRIDE: 'warning' }
      steps.forEach((s, i) => {
        if (i < 4) {
          this.startCheckSteps[i].status = statusMap[s.status] || 'wait'
          this.startCheckSteps[i].message = s.message || ''
          this.startCheckSteps[i].details = s.details || []
          this.startCheckSteps[i].overridable = s.overridable === true
        }
      })
      // 第一个 FAIL 为 active；无 FAIL 则指向最后一步
      const failIdx = steps.findIndex(s => s.status === 'FAIL')
      this.startCheckActiveStep = failIdx >= 0 ? failIdx : Math.min(steps.length, 3)
      // 全通过 = 无 FAIL（PASS 或 OVERRIDE 都算走通）
      this.startCheckAllPassed = steps.length === 4 && steps.every(s => s.status === 'PASS' || s.status === 'OVERRIDE')
    },
    // 是否可豁免：非加载中、未全通过、排产检查(step1)为 FAIL 且后端标记可豁免
    // （仅"完全未排产"的急单可豁免；厂内工序未指派机台为硬约束，不能豁免，须先去甘特派机台）
    canOverrideStart() {
      return !this.startCheckRunning
        && !this.startCheckAllPassed
        && this.startCheckSteps[1]
        && this.startCheckSteps[1].status === 'error'
        && this.startCheckSteps[1].overridable === true
    },
    // 排产检查硬性拦截（厂内未派机台 / 厂内工序缺负责人）：不提供豁免，跳甘特处理。
    // 外协 VENDOR 任务无内部负责人指派入口，不参与负责人拦截
    isScheduleHardBlock() {
      const s = this.startCheckSteps[1]
      if (this.startCheckRunning || this.startCheckAllPassed || !s || s.status !== 'error' || s.overridable !== false) {
        return false
      }
      const details = s.details || []
      return details.some(d => d.execType === 'INHOUSE' && !d.assigned)
        || details.some(d => d.execType === 'INHOUSE' && !d.leaderAssigned)
    },
    // 缺负责人优先提示补负责人，否则提示派机台
    hardBlockButtonText() {
      const details = (this.startCheckSteps[1] && this.startCheckSteps[1].details) || []
      return details.some(d => d.execType === 'INHOUSE' && !d.leaderAssigned)
        ? '去甘特指派负责人' : '去甘特指派机台'
    },
    // 硬性拦截时跳转甘特排产处理
    goAssignMachine() {
      this.startCheckOpen = false
      this.$router.push({ path: '/mes/pro/gantt', query: { workorderId: this.startCheckWorkorderId } })
    },
    // 豁免开工：填理由 → force=true 重走四步
    handleOverrideStart() {
      this.$modal.prompt('排产检查未通过，确认豁免开工？请填写豁免理由（将记入工单变更记录）', '豁免开工', {
        inputPlaceholder: '如：急单优先，事后补排产',
        inputValidator: (v) => (v && v.trim()) ? true : '豁免理由不能为空'
      }).then(({ value }) => {
        this.startCheckRunning = true
        startWorkorderWithCheck(this.startCheckWorkorderId, true, value.trim()).then(r => {
          this.applyStartCheckResult(r.data || [])
          if (this.startCheckAllPassed) {
            this.$modal.msgSuccess('已豁免开工')
          }
        }).catch(() => {}).finally(() => {
          this.startCheckRunning = false
          if (this.startCheckAllPassed) {
            this.getList()
          }
        })
      }).catch(() => {})
    },
    // 步骤图标状态映射
    stepIconStatus(status) {
      if (status === 'success') return 'success'
      if (status === 'error') return 'error'
      if (status === 'wait') return 'wait'
      return 'finish' // warning(OVERRIDE) 等 → finish(打勾)
    },
    // 排产：跳转甘特图排产页面
    handleSchedule(row) {
      this.$router.push({
        path: '/mes/pro/gantt',
        query: { workorderId: row.workorderId }
      })
    },
  },
}
</script>

<style scoped>
/* 操作列文字按钮紧凑排布：固定每行 5 个，两行展示 */
:deep(.compact-actions .cell) {
  padding: 2px !important;
  display: grid;
  grid-template-columns: repeat(5, max-content);
  justify-content: center;
  gap: 2px 4px;
}
:deep(.compact-actions .el-button) {
  margin: 0 !important;
  padding: 0 2px !important;
  height: auto;
  font-size: 12px;
  line-height: 22px;
  justify-self: center;
}
.proc-timeline {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  justify-content: flex-start;
  overflow-x: auto;
  overflow-y: hidden;
  padding-bottom: 2px;
}
.proc-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex: 0 0 auto;
  white-space: nowrap;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 10px;
  cursor: pointer;
  line-height: 18px;
  border: 1px solid transparent;
}
.proc-chip em { font-style: normal; opacity: .85; flex: none; }
.proc-link {
  flex: 0 0 14px;
  height: 2px;
  margin: 0 2px;
  border-radius: 1px;
  background: #dcdfe6;
}
.proc-link.chip-done { background: #a8d98a; }
.proc-link.chip-current { background: #efc98e; }
.chip-done { color: #67c23a; background: #f0f9eb; border-color: #e1f3d8; }
.chip-current { color: #e6a23c; background: #fdf6ec; border-color: #faecd8; }
.chip-pending { color: #909399; background: #f4f4f5; border-color: #e9e9eb; }
.proc-chip:hover { filter: brightness(0.95); }
.mt2 { margin-top: 2px; }
.ex-tag { cursor: pointer; }
.ex-line { display: flex; align-items: center; gap: 8px; line-height: 24px; }
.ex-meta { color: #606266; font-size: 12px; }
</style>
