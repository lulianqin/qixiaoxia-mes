<template>
  <div class="app-container">
    <!-- 搜索栏 -->
    <el-form :model="queryParams" ref="queryFormRef" :inline="true" v-show="showSearch" label-width="90px">
          <el-form-item label="报工编码" prop="feedbackCode">
            <el-input v-model="queryParams.feedbackCode" placeholder="请输入报工编码" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="工单名称" prop="workorderName">
            <el-input v-model="queryParams.workorderName" placeholder="请输入工单名称" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="工作站名称" prop="workstationName">
            <el-input v-model="queryParams.workstationName" placeholder="请输入工作站名称" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="请选择状态" clearable style="width: 100%; min-width: 160px" size="default">
              <el-option
                v-for="item in statusOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="报工类型" prop="feedbackType">
            <el-select v-model="queryParams.feedbackType" placeholder="请选择报工类型" clearable style="width: 100%; min-width: 160px" size="default">
              <el-option
                v-for="item in feedbackTypeOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" size="small" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" size="small" @click="resetQuery">重置</el-button>
          </el-form-item>
    </el-form>

    <!-- 工具栏 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" size="small" @click="handleAdd" v-hasPermi="['mes:pro:feedback:add']">新增报工</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" size="small" :disabled="single" @click="handleUpdate()" v-hasPermi="['mes:pro:feedback:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" size="small" :disabled="multiple" @click="handleDelete()" v-hasPermi="['mes:pro:feedback:remove']">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="CircleCheck" size="small" :disabled="multiple" @click="handleBatchConfirm" v-hasPermi="['mes:pro:feedback:edit']">批量确认</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Check" size="small" :disabled="multiple" @click="handleBatchAudit" v-hasPermi="['mes:pro:feedback:edit']">批量审核</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Download" size="small" @click="handleExport" v-hasPermi="['mes:pro:feedback:export']">导出</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <!-- 表格 -->
    <el-table v-loading="loading" :data="dataList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="报工编码" align="center" prop="feedbackCode" width="150">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="handleView(scope.row)" v-hasPermi="['mes:pro:feedback:query']">{{ scope.row.feedbackCode }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="工单名称" align="center" prop="workorderName" min-width="140" :show-overflow-tooltip="true" />
      <el-table-column label="工序名称" align="center" prop="processName" width="120" :show-overflow-tooltip="true" />
      <el-table-column label="工作站" align="center" prop="workstationName" width="120" :show-overflow-tooltip="true" />
      <el-table-column label="报工类型" align="center" prop="feedbackType" width="110" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ feedbackTypeLabelMap[scope.row.feedbackType] || scope.row.feedbackType }}</span>
        </template>
      </el-table-column>
      <el-table-column label="合格数" align="center" prop="quantityQualified" width="80" :show-overflow-tooltip="true" />
      <el-table-column label="不合格数" align="center" prop="quantityUnqualified" width="90" :show-overflow-tooltip="true" />
      <el-table-column label="检验状态" align="center" width="100">
        <template #default="scope">
          <el-tag v-if="scope.row.qcStatus && scope.row.qcStatus !== 'NONE'" size="small"
            :type="qcTagType(scope.row.qcStatus)" style="cursor: pointer"
            @click="goIpqc(scope.row)">{{ qcTagText(scope.row.qcStatus) }}</el-tag>
          <span v-else style="color: #909399">-</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" prop="status" width="85">
        <template #default="scope">
          <el-tag :type="statusTagMap[scope.row.status] || 'info'" size="small">{{ statusLabelMap[scope.row.status] || scope.row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="报工人" align="center" prop="nickName" width="90" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.nickName || scope.row.userName || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="报工时间" align="center" prop="feedbackTime" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ parseTime(scope.row.feedbackTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column fixed="right" label="操作" align="center" width="380" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="success" size="small" icon="CircleCheck" @click="handleConfirm(scope.row)" v-if="scope.row.status==='PREPARE'" v-hasPermi="['mes:pro:feedback:edit']">确认</el-button>
          <el-button link type="primary" size="small" icon="Check" @click="handleAudit(scope.row)" v-if="scope.row.status==='CONFIRMED'" v-hasPermi="['mes:pro:feedback:edit']">审核</el-button>
          <el-button link type="primary" size="small" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['mes:pro:feedback:edit']">修改</el-button>
          <el-button link type="primary" size="small" icon="Box" @click="handleReceipt(scope.row)" v-hasPermi="['mes:pro:feedback:query']">入库</el-button>
          <el-button link type="info" size="small" icon="Document" @click="handleViewChanges(scope.row)" v-hasPermi="['mes:pro:feedback:query']">痕迹</el-button>
          <el-button link type="primary" size="small" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['mes:pro:feedback:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页 -->
    <pagination
      v-show="total > 0"
      :total="total"
      v-model:current-page="queryParams.pageNum"
      v-model:page-size="queryParams.pageSize"
      @pagination="getList"
    />

    <!-- 新增/修改/查看对话框 -->
    <el-dialog :title="title" v-model="open" width="1000px" top="5vh" append-to-body :close-on-click-modal="false" @close="cancel">
      <div class="feedback-body">
        <!-- 区块1: 报工信息 -->
        <section class="feedback-section">
          <h4 class="section-title">报工信息</h4>
          <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
            <!-- 第1行：生产任务 + 填单联动提示 -->
            <el-row>
              <el-col :span="18">
                <el-form-item label="生产任务" prop="taskName">
                  <el-input v-model="form.taskName" placeholder="请选择生产任务（自动填充工单/工序/产品信息）" readonly>
                    <template #append v-if="optType !== 'view'">
                      <el-button icon="Search" @click="handleTaskSelect" />
                    </template>
                  </el-input>
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第2行：报工编码 + 报工类型 -->
            <el-row>
              <el-col :span="12">
                <el-form-item label="报工编码" prop="feedbackCode">
                  <el-input v-model="form.feedbackCode" placeholder="自动生成" :disabled="optType !== 'add'">
                    <template #append v-if="optType === 'add'">
                      <el-button icon="Refresh" @click="generateFeedbackCode" :loading="genLoading">生成</el-button>
                    </template>
                  </el-input>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="报工类型" prop="feedbackType">
                  <el-select v-model="form.feedbackType" placeholder="请选择报工类型" style="width: 100%">
                    <el-option
                      v-for="item in feedbackTypeOptions"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第3行：工单 + 产品物料 -->
            <el-row>
              <el-col :span="16">
                <el-form-item label="生产工单" prop="workorderName">
                  <el-input v-model="form.workorderName" placeholder="请选择生产工单" readonly>
                    <template #append v-if="optType !== 'view'">
                      <el-button icon="Search" @click="handleWorkorderSelect" />
                    </template>
                  </el-input>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="产品物料">
                  <el-input v-model="form.itemName" placeholder="自动填充" disabled />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第4行：工序 + 工作站 -->
            <el-row>
              <el-col :span="12">
                <el-form-item label="工序">
                  <el-input v-model="form.processName" placeholder="自动填充" disabled />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="工作站名称">
                  <el-input v-model="form.workstationName" placeholder="点击右侧按钮选择工作站" readonly>
                    <template #append>
                      <el-button icon="Search" @click="handleWorkstationSelect" />
                    </template>
                  </el-input>
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第6行：流转卡（可选，后端自动带默认卡） -->
            <el-row>
              <el-col :span="12">
                <el-form-item label="流转卡">
                  <el-select v-model="form.cardId" placeholder="不选则自动取工单默认卡" clearable :disabled="optType === 'view'" style="width: 100%" @focus="loadCardOptions">
                    <el-option v-for="c in cardOptions" :key="c.cardId" :label="c.cardCode + (c.status ? ' (' + (cardStatusLabel(c.status)) + ')' : '')" :value="c.cardId" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 上机数量：选择任务后由后端按工艺位置权威预填，人工调整与默认值不一致时后端留痕 -->
            <el-row>
              <el-col :span="8">
                <el-form-item :label="form.inputUnitName ? '上机数量(' + form.inputUnitName + ')' : '上机数量'" prop="quantityInput">
                  <el-input-number v-model="form.quantityInput" :min="0" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="16" v-if="processIsProductionEnd === 'Y'">
                <el-form-item label="完工">
                  <el-checkbox v-model="form.completeFlag" true-value="Y" false-value="N" :disabled="optType === 'view'">
                    本次报工后完成工单
                  </el-checkbox>
                  <span style="color: #909399; font-size: 12px; margin-left: 8px">生产完成不代表交付完成，后续入库/出库节点继续执行</span>
                </el-form-item>
              </el-col>
            </el-row>

            <el-row v-if="form.completeFlag === 'Y'">
              <el-col :span="24">
                <el-form-item label="完工原因">
                  <el-input v-model="form.completeReason" placeholder="欠产强制完工时填写原因" :disabled="optType === 'view'" />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第7行：报工数量 + 合格 + 不合格 -->
            <el-row>
              <el-col :span="8">
                <el-form-item :label="form.outputUnitName ? '报工数量(' + form.outputUnitName + ')' : '报工数量'" prop="quantityFeedback">
                  <el-input-number v-model="form.quantityFeedback" :min="0" disabled style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="合格数" prop="quantityQualified">
                  <el-input-number v-model="form.quantityQualified" :min="0" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="不合格数" prop="quantityUnqualified">
                  <el-input-number v-model="form.quantityUnqualified" :min="0" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第8行：工废 + 料废 + 待检 -->
            <el-row>
              <el-col :span="8">
                <el-form-item label="工废" prop="quantityLaborScrap">
                  <el-input-number v-model="form.quantityLaborScrap" :min="0" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="料废" prop="quantityMaterialScrap">
                  <el-input-number v-model="form.quantityMaterialScrap" :min="0" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="待检测" prop="quantityUncheck">
                  <el-input-number v-model="form.quantityUncheck" :min="0" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 报工扩展属性：工序参数模版中 paramGroup=FEEDBACK_EXT 的字段（收袋工/工时/件数等），按参数类型渲染 -->
            <el-row v-for="p in feedbackExtParams" :key="'ext-' + p.templateId">
              <el-col :span="8">
                <el-form-item :label="p.paramName">
                  <el-select
                    v-if="p.paramType === 'PERSON'"
                    v-model="p.actualUserId"
                    filterable
                    clearable
                    :disabled="optType === 'view'"
                    placeholder="请选择人员"
                    style="width: 100%"
                    @change="onExtPersonChange(p)"
                  >
                    <el-option v-for="u in personOptions" :key="u.userId" :label="u.nickName || u.userName" :value="u.userId" />
                  </el-select>
                  <el-select
                    v-else-if="p.paramType === 'ENUM'"
                    v-model="p.actualValue"
                    :disabled="optType === 'view'"
                    placeholder="请选择"
                    style="width: 100%"
                  >
                    <el-option v-for="opt in parseEnumValues(p.enumValues)" :key="opt" :label="opt" :value="opt" />
                  </el-select>
                  <el-date-picker
                    v-else-if="p.paramType === 'DATE'"
                    v-model="p.actualValue"
                    type="date"
                    value-format="YYYY-MM-DD"
                    :disabled="optType === 'view'"
                    placeholder="请选择日期"
                    style="width: 100%"
                  />
                  <el-select
                    v-else-if="p.paramType === 'BOOLEAN'"
                    v-model="p.actualValue"
                    :disabled="optType === 'view'"
                    placeholder="请选择"
                    style="width: 100%"
                  >
                    <el-option label="是" value="1" />
                    <el-option label="否" value="0" />
                  </el-select>
                  <el-input
                    v-else-if="p.paramType === 'INT' || p.paramType === 'DECIMAL'"
                    v-model="p.actualValue"
                    type="number"
                    :disabled="optType === 'view'"
                    :placeholder="'请输入' + p.paramName"
                  >
                    <template #append v-if="p.unit">{{ p.unit }}</template>
                  </el-input>
                  <el-input v-else v-model="p.actualValue" :disabled="optType === 'view'" :placeholder="'请输入' + p.paramName">
                    <template #append v-if="p.unit">{{ p.unit }}</template>
                  </el-input>
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第9行：报工渠道 + 操作工 + 生产批号 -->
            <el-row>
              <el-col :span="8">
                <el-form-item label="报工渠道" prop="feedbackChannel">
                  <el-select v-model="form.feedbackChannel" placeholder="请选择" style="width: 100%">
                    <el-option label="PC端" value="PC" />
                    <el-option label="Pad端" value="PAD" />
                    <el-option label="扫码" value="SCAN" />
                    <el-option label="微信" value="WECHAT" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="操作工" prop="userName">
                  <el-input v-model="form.userName" placeholder="默认当前报工人" :disabled="optType === 'add' || optType === 'view'" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="生产批号" prop="lotNumber">
                  <el-input v-model="form.lotNumber" placeholder="按产品批次配置自动生成" :disabled="optType === 'add' || optType === 'view'" />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第10行：报工时间 + 备注 -->
            <el-row>
              <el-col :span="12">
                <el-form-item label="报工时间" prop="feedbackTime">
                  <el-date-picker
                    v-model="form.feedbackTime"
                    type="datetime"
                    placeholder="默认当前时间"
                    style="width: 100%"
                    value-format="YYYY-MM-DD HH:mm:ss"
                    :disabled="optType === 'add' || optType === 'view'"
                  />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 第11行：备注 -->
            <el-row>
              <el-col :span="24">
                <el-form-item label="备注" prop="remark">
                  <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="请输入备注" />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </section>

        <!-- 区块2: 物料消耗 -->
        <section class="feedback-section">
          <h4 class="section-title">物料消耗</h4>
          <div style="margin-bottom: 10px">
            <el-button type="primary" size="small" icon="Plus" @click="handleSelectOtherItem" v-hasPermi="['mes:pro:feedback:add']">选择其他物料</el-button>
            <span style="color: #909399; font-size: 12px; margin-left: 8px">优先带出 工序BOM → 路线工序BOM → 产品BOM → 产品本身，可再选其他物料</span>
          </div>
          <el-table :data="consumeList" border size="small">
            <el-table-column label="物料" align="center" min-width="240">
              <template #default="scope">
                <div>{{ scope.row.itemCode }} {{ scope.row.itemName }}</div>
                <el-tag v-if="scope.row.sourceLabel" size="small" :type="consumeSourceTagType(scope.row.sourceType)">{{ scope.row.sourceLabel }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="消耗数量" align="center" prop="quantity" width="140">
              <template #default="scope">
                <el-input-number v-model="scope.row.quantity" :min="0" size="small" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="操作" align="center" width="80">
              <template #default="scope">
                <el-button link type="danger" size="small" icon="Delete" @click="handleDeleteConsume(scope.$index)" v-hasPermi="['mes:pro:feedback:remove']" />
              </template>
            </el-table-column>
          </el-table>
          <div v-if="consumeList.length === 0" style="text-align: center; padding: 20px; color: #909399;">暂无物料消耗数据，可点击「选择其他物料」添加</div>
        </section>

        <!-- 区块3: 退料（有退料才生成退料单，审核后独立过账） -->
        <section class="feedback-section">
          <h4 class="section-title">退料</h4>
          <div style="margin-bottom: 10px">
            <el-button type="primary" size="small" icon="Plus" @click="handleAddReturn" v-hasPermi="['mes:pro:feedback:add']">新增退料</el-button>
            <span style="color: #909399; font-size: 12px; margin-left: 8px">退料数量按物料主单位填写，提交生成退料单草稿，审核后独立过账</span>
          </div>
          <el-table :data="returnList" border size="small">
            <el-table-column label="退料物料" align="center" min-width="220">
              <template #default="scope">
                <el-select v-model="scope.row.itemId" filterable size="small" placeholder="选择物料" style="width: 100%" @change="onReturnItemChange(scope.row)">
                  <el-option v-for="c in consumeItemOptions" :key="c.itemId" :label="c.itemCode + ' ' + c.itemName" :value="c.itemId" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="退料数量" align="center" prop="quantityRt" width="130">
              <template #default="scope">
                <el-input-number v-model="scope.row.quantityRt" :min="0" size="small" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="操作" align="center" width="80">
              <template #default="scope">
                <el-button link type="danger" size="small" icon="Delete" @click="handleDeleteReturn(scope.$index)" />
              </template>
            </el-table-column>
          </el-table>
          <div v-if="returnList.length === 0" style="text-align: center; padding: 20px; color: #909399;">暂无退料数据</div>
        </section>

        <!-- 区块4: 工序参数（无报工可见参数时整块隐藏） -->
        <section v-if="processParams.length > 0" class="feedback-section">
          <h4 class="section-title">工序参数</h4>
          <el-table :data="processParams" border size="small">
            <el-table-column label="参数名称" align="center" prop="paramName" min-width="130"  :show-overflow-tooltip="true" />
            <el-table-column label="单位" align="center" prop="unit" width="80"  :show-overflow-tooltip="true" />
            <el-table-column label="标准范围" align="center" min-width="140">
              <template #default="scope">
                <span>{{ formatRange(scope.row) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="标准图样" align="center" width="70">
              <template #default="scope">
                <image-preview v-if="scope.row.imageUrl" :src="scope.row.imageUrl" :width="40" :height="40" />
                <span v-else style="color: #909399">-</span>
              </template>
            </el-table-column>
            <el-table-column label="实际值" align="center" prop="actualValue" min-width="150">
              <template #default="scope">
                <el-input v-model="scope.row.actualValue" size="small" placeholder="请输入" :disabled="optType === 'view'" />
              </template>
            </el-table-column>
            <el-table-column label="偏差" align="center" width="80">
              <template #default="scope">
                <el-tag v-if="scope.row.isDeviation === 'Y'" type="danger" size="small">偏差</el-tag>
                <el-tag v-else-if="scope.row.isDeviation === 'N'" type="success" size="small">正常</el-tag>
                <span v-else style="color: #909399">-</span>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="processParams.some(p => p.isDeviation === 'Y')" style="margin-top: 10px; color: #f56c6c; font-size: 12px;">
            <el-icon><Warning /></el-icon> 存在偏差参数，请核对实际值是否符合工艺要求
          </div>
        </section>
      </div>

      <!-- 工作站选择弹窗 -->
      <WorkstationSelect ref="wsSelectRef" @onSelected="onWorkstationSelected" />
      <taskSelect ref="taskSelectRef" @onSelected="onTaskSelected" />
      <workorderSelect ref="woSelectRef" @onSelected="onWorkorderSelected" />
      <ItemSelect ref="itemSelectRef" @onSelected="onOtherItemSelected" />

      <template #footer>
        <div class="dialog-footer">
          <el-button icon="Document" @click="handleViewChanges({ recordId: form.recordId, feedbackCode: form.feedbackCode })"
            v-if="form.recordId != null" v-hasPermi="['mes:pro:feedback:query']">修改痕迹</el-button>
          <el-button type="primary" @click="submitForm" v-if="optType !== 'view'">确 定</el-button>
          <el-button @click="cancel">关 闭</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 修改痕迹抽屉：上机数量默认值人工调整 / 报工编辑前后差异 -->
    <el-drawer v-model="changeOpen" :title="'修改痕迹' + (changeFeedbackCode ? ' · ' + changeFeedbackCode : '')" size="620px" append-to-body>
      <el-table v-loading="changeLoading" :data="changeList" border size="small">
        <el-table-column label="时间" align="center" prop="createTime" width="180"  :show-overflow-tooltip="true" />
        <el-table-column label="操作人" align="center" prop="createBy" width="90"  :show-overflow-tooltip="true" />
        <el-table-column label="字段名" align="center" width="110" :show-overflow-tooltip="true"><template #default="scope">{{ scope.row.fieldLabel || scope.row.fieldName }}</template></el-table-column>
        <el-table-column label="原值" align="center" prop="oldValue" width="80"  :show-overflow-tooltip="true" />
        <el-table-column label="新值" align="center" prop="newValue" width="80"  :show-overflow-tooltip="true" />
        <el-table-column label="变更说明" align="center" prop="changeReason" min-width="150" :show-overflow-tooltip="true" />
      </el-table>
      <el-empty v-if="!changeLoading && changeList.length === 0" description="暂无修改痕迹" />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, getCurrentInstance } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Warning } from '@element-plus/icons-vue'
import { listFeedback, getFeedback, addFeedback, updateFeedback, delFeedback, confirmFeedback, auditFeedback, batchConfirmFeedback, batchAuditFeedback, getConsumeDefaults, getFeedbackChanges, getInputDefault, getQualifiedDefault, getProcessConfig, getReceiptDraft, getPersonOptions } from '@/api/mes/pro/feedback'
import { getTask } from '@/api/mes/pro/task'
import { listParamTemplateByProcessId } from '@/api/mes/pro/paramtemplate'
import { genSerialCode } from '@/api/mes/sys/autocoderule'
import { listProcard } from '@/api/mes/pro/procard'
import WorkstationSelect from '@/components/workstationSelect/single.vue'
import taskSelect from '@/components/taskSelect/single.vue'
import workorderSelect from '@/components/workorderSelect/single.vue'
import ItemSelect from '@/components/itemSelect/single.vue'
import useUserStore from '@/store/modules/user'

const { proxy } = getCurrentInstance() as any
const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

// 检验状态标签（聚合自关联工序检 IPQC）
const QC_TAG: Record<string, { type: string; text: string }> = {
  PASSED: { type: 'success', text: '检验合格' },
  CONCESSION: { type: 'warning', text: '让步接收' },
  PENDING: { type: 'info', text: '待检验' },
  FAILED: { type: 'danger', text: '检验不合格' }
}
function qcTagType(s: string) { return (QC_TAG[s]?.type as any) || 'info' }
function qcTagText(s: string) { return QC_TAG[s]?.text || s }
function goIpqc(row: any) {
  if (!row.ipqcId) return
  router.push({ path: '/qc/qcipqc', query: { openId: String(row.ipqcId), ro: '1' } })
}

// 流转卡状态字典（后端字典 mes_pro_card_status，禁硬编码 Record<string,string>）
const { mes_pro_card_status: cardStatusDict } = proxy.useDict('mes_pro_card_status')

// ==================== 常量映射 ====================
const statusOptions = [
  { label: '待确认', value: 'PREPARE' },
  { label: '已确认', value: 'CONFIRMED' },
  { label: '已审核', value: 'AUDITED' },
]
const statusLabelMap: Record<string, string> = { PREPARE: '待确认', CONFIRMED: '已确认', AUDITED: '已审核' }
const statusTagMap: Record<string, string> = { PREPARE: 'warning', CONFIRMED: 'success', AUDITED: '' }

const feedbackTypeOptions = [
  { label: '自制报工', value: 'INTERNAL' },
  { label: '外发代填', value: 'OUTSOURCE_AGENT' },
  { label: '外发直填', value: 'OUTSOURCE_VENDOR' },
]
const feedbackTypeLabelMap: Record<string, string> = { INTERNAL: '自制报工', OUTSOURCE_AGENT: '外发代填', OUTSOURCE_VENDOR: '外发直填' }

// ==================== 响应式状态 ====================
const loading = ref(true)
const open = ref(false)
const showSearch = ref(true)
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref('')
const optType = ref('')
const genLoading = ref(false)
const ids = ref<number[]>([])
const dataList = ref<any[]>([])

// 修改痕迹抽屉
const changeOpen = ref(false)
const changeLoading = ref(false)
const changeList = ref<any[]>([])
const changeFeedbackCode = ref('')

const queryFormRef = ref()
const formRef = ref()
const wsSelectRef = ref()
const taskSelectRef = ref()
const woSelectRef = ref()
const itemSelectRef = ref()
const itemSelectTarget = ref<any>(null)

// 物料消耗列表（Tab2 内联编辑表格数据）
interface ConsumeItem {
  id?: number
  itemId: number | null
  itemCode: string
  itemName: string
  quantity: number
  batchCode: string
  sourceType?: string
  sourceLabel?: string
}
const consumeList = ref<ConsumeItem[]>([])

// 退料列表（退料页签，有数据才生成退料单）
interface ReturnItem {
  itemId: number | null
  itemCode: string
  itemName: string
  quantityRt: number
  batchCode: string
}
const returnList = ref<ReturnItem[]>([])
// 当前工序是否生产末道（控制完工勾选框显隐）
const processIsProductionEnd = ref('N')

// 工序参数列表（Tab3，新增时从参数模板加载，提交时回传后端做偏差判定）
interface ParamItem {
  templateId: number | null
  workorderParamId: number | null
  paramName: string
  paramGroup?: string
  paramType?: string
  enumValues?: string
  unit: string
  minValue: number | null
  maxValue: number | null
  actualValue: string
  actualUserId?: number | null
  isDeviation: string | null
}
const paramList = ref<ParamItem[]>([])
// 人员候选（报工扩展属性 paramType=PERSON，如收袋工）
const personOptions = ref<{ userId: number; userName: string; nickName: string }[]>([])
function loadPersonOptions() {
  if (personOptions.value.length > 0) return
  getPersonOptions().then((res: any) => {
    personOptions.value = res.data || []
    syncPersonSelections()
  }).catch(() => {})
}
/** 历史数据只有 actualValue（姓名）没有 actualUserId，按姓名回填选中项 */
function syncPersonSelections() {
  paramList.value.forEach(p => {
    if (p.paramType !== 'PERSON' || p.actualUserId != null || !p.actualValue) return
    const user = personOptions.value.find(u => u.nickName === p.actualValue || u.userName === p.actualValue)
    if (user) p.actualUserId = user.userId
  })
}

/** 解析枚举参数可选值（后端存 JSON 数组，兼容逗号分隔） */
function parseEnumValues(raw?: string): string[] {
  if (!raw) return []
  try {
    const arr = JSON.parse(raw)
    return Array.isArray(arr) ? arr.map((v: any) => String(v)) : []
  } catch {
    return raw.split(',').map(s => s.trim()).filter(Boolean)
  }
}

/** 人员参数选中后同步显示值（actualValue 存昵称，actualUserId 存用户ID） */
function onExtPersonChange(p: ParamItem) {
  const user = personOptions.value.find(u => u.userId === p.actualUserId)
  p.actualValue = user ? (user.nickName || user.userName) : ''
}

/** 格式化参数标准范围显示 */
function formatRange(row: ParamItem): string {
  const hasMin = row.minValue != null
  const hasMax = row.maxValue != null
  if (hasMin && hasMax) return `${row.minValue} ~ ${row.maxValue}`
  if (hasMin) return `≥ ${row.minValue}`
  if (hasMax) return `≤ ${row.maxValue}`
  return '-'
}

const queryParams = reactive<any>({
  pageNum: 1,
  pageSize: 10,
  feedbackCode: null,
  workorderName: null,
  workstationName: null,
  status: null,
  feedbackType: null,
})

const form = reactive<any>({
  recordId: null,
  feedbackCode: null,
  feedbackType: 'INTERNAL',
  taskId: null,
  workorderId: null,
  workorderName: null,
  cardId: null,
  processId: null,
  processName: null,
  workstationId: null,
  workstationName: null,
  itemId: null,
  itemName: null,
  routeId: null,
  inputUnitCode: null,
  inputUnitName: null,
  outputUnitCode: null,
  outputUnitName: null,
  rtIssueId: null,
  rtIssueCode: null,
  completeFlag: 'N',
  completeReason: null,
  quantityInput: null,
  quantityFeedback: 0,
  quantityQualified: 0,
  quantityUnqualified: 0,
  quantityLaborScrap: 0,
  quantityMaterialScrap: 0,
  quantityUncheck: 0,
  feedbackChannel: 'PC',
  userName: null,
  lotNumber: null,
  feedbackTime: null,
  remark: null,
})

const rules = {
  feedbackCode: [
    { required: true, message: '报工编码不能为空，请点击生成按钮自动生成', trigger: 'blur' },
  ],
  feedbackType: [
    { required: true, message: '报工类型不能为空', trigger: 'blur' },
  ],
  taskId: [
    { required: true, message: '生产任务不能为空', trigger: 'blur' },
  ],
  workorderId: [
    { required: true, message: '生产工单不能为空', trigger: 'blur' },
  ],
  quantityFeedback: [
    { required: true, message: '报工数量不能为空', trigger: 'blur' },
  ],
}

// 报工数量自动累计：合格 + 不合格 + 工废 + 料废 + 待检测（输入框禁用，仅展示）
watch(() => [form.quantityQualified, form.quantityUnqualified, form.quantityLaborScrap,
  form.quantityMaterialScrap, form.quantityUncheck], () => {
  form.quantityFeedback = Number(form.quantityQualified || 0)
    + Number(form.quantityUnqualified || 0)
    + Number(form.quantityLaborScrap || 0)
    + Number(form.quantityMaterialScrap || 0)
    + Number(form.quantityUncheck || 0)
}, { immediate: true })

// ==================== 列表查询 ====================
function getList() {
  loading.value = true
  listFeedback(queryParams).then((response: any) => {
    dataList.value = response.rows
    total.value = response.total
    loading.value = false
  }).catch(() => {
    loading.value = false
  })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryFormRef')
  queryParams.status = null
  handleQuery()
}

function handleSelectionChange(selection: any[]) {
  ids.value = selection.map((item) => item.recordId)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

// ==================== 自动生成报工编码 ====================
function generateFeedbackCode() {
  genLoading.value = true
  genSerialCode('FEEDBACK_CODE').then((r: any) => {
    form.feedbackCode = r.data || r
    genLoading.value = false
  }).catch(() => {
    genLoading.value = false
  })
}

// ==================== 任务变更 → 自动填充工单信息 ====================
function handleTaskChange(taskId: number | null | undefined) {
  if (!taskId || taskId <= 0) {
    return
  }
  getTask(taskId).then((response: any) => {
    const task = response.data
    if (task) {
      form.workorderId = task.workorderId
      form.workorderName = task.workorderName || null
      form.processId = task.processId
      form.processName = task.processName || null
      form.workstationId = task.workstationId
      form.workstationName = task.workstationName || null
      form.itemId = task.itemId
      form.itemName = task.itemName || null
      form.routeId = task.routeId || null
      loadProcessConfig(task.routeId, task.processId)
      fetchConsumeDefaults(task.workorderId, task.processId)
    }
  }).catch(() => {
    // 任务查询失败不做处理，用户可手动填写
  })
}

// ==================== 任务选择 ====================
function handleTaskSelect() {
  taskSelectRef.value?.open()
}

function onTaskSelected(row: any) {
  if (row) {
    form.taskId = row.taskId
    form.taskName = row.taskName
    form.workorderId = row.workorderId
    form.workorderName = row.workorderName
    form.processId = row.processId
    form.processName = row.processName
    form.workstationId = row.workstationId
    form.workstationName = row.workstationName
    form.itemId = row.itemId
    form.itemName = row.itemName
    form.routeId = row.routeId
    // 上机数量默认值由后端按工艺位置权威计算（任务列表接口不富化），前端不自算
    form.quantityInput = null
    getInputDefault(row.taskId).then((res: any) => {
      if (form.taskId === row.taskId) form.quantityInput = res.data ?? null
    }).catch(() => {
      // 全局响应拦截器已提示错误；默认值仅为便利，失败时用户可手工填写，不再二次 toast
    })
    // 合格数默认带上一道工序审定合格数（首道工序无默认值，保持 0）
    form.quantityQualified = 0
    getQualifiedDefault(row.taskId).then((res: any) => {
      if (form.taskId === row.taskId && res.data != null) form.quantityQualified = Number(res.data)
    }).catch(() => {})
    fetchConsumeDefaults(row.workorderId, row.processId)
    if (row.processId) loadParamTemplates(row.processId)
    loadProcessConfig(row.routeId, row.processId)
  }
}

/** 加载工序报工配置：投入/产出单位、是否生产末道 */
function loadProcessConfig(routeId: number | null, processId: number | null) {
  if (!routeId || !processId) {
    processIsProductionEnd.value = 'N'
    return
  }
  getProcessConfig(routeId, processId).then((res: any) => {
    const cfg = res.data || {}
    form.inputUnitCode = cfg.inputUnitCode || null
    form.inputUnitName = cfg.inputUnitName || null
    form.outputUnitCode = cfg.outputUnitCode || null
    form.outputUnitName = cfg.outputUnitName || null
    processIsProductionEnd.value = cfg.isProductionEnd || 'N'
  }).catch(() => {
    processIsProductionEnd.value = 'N'
  })
}

/** 加载工序参数模板（只加载报工可见 isReportVisible=Y 的），填充到 paramList 供操作工填报 */
function loadParamTemplates(processId: number) {
  listParamTemplateByProcessId(processId).then((res: any) => {
    const templates = (res.data || []).filter((t: any) => t.isReportVisible === 'Y' && t.enableFlag === '1')
    paramList.value = templates.map((t: any) => ({
      templateId: t.templateId,
      workorderParamId: null,
      paramName: t.paramName,
      paramGroup: t.paramGroup || '',
      paramType: t.paramType || '',
      enumValues: t.enumValues || '',
      unit: t.unit || '',
      minValue: t.minValue,
      maxValue: t.maxValue,
      imageUrl: t.imageUrl,
      actualValue: '',
      actualUserId: null,
      isDeviation: null,
    }))
    syncPersonSelections()
  })
}

// ==================== 工单选择 ====================
function handleWorkorderSelect() {
  woSelectRef.value?.open()
}

function onWorkorderSelected(row: any) {
  if (row) {
    form.workorderId = row.workorderId
    form.workorderName = row.workorderName
    form.itemId = row.productId
    form.itemName = row.productName
    form.cardId = null
    cardOptions.value = []
    fetchConsumeDefaults(row.workorderId)
  }
}

// ==================== 流转卡选择 ====================
const cardOptions = ref<any[]>([])
const cardStatusLabel = (s: string) => cardStatusDict.value?.find((d: any) => d.value === s)?.label || s
function loadCardOptions() {
  if (!form.workorderId) return
  listProcard({ workorderId: form.workorderId, status: 'ACTIVE', pageNum: 1, pageSize: 50 }).then((res: any) => {
    cardOptions.value = res.rows || []
  }).catch(() => {})
}

// ==================== 工作站选择 ====================
function handleWorkstationSelect() {
  wsSelectRef.value?.open()
}

function onWorkstationSelected(row: any) {
  if (row) {
    form.workstationId = row.workstationId
    form.workstationName = row.workstationName
  }
}

// ==================== 物料消耗管理 ====================
/** 选择其他物料（工序BOM/产品BOM之外） */
function handleSelectOtherItem() {
  itemSelectRef.value?.open()
}

function onOtherItemSelected(item: any) {
  if (!item) return
  if (consumeList.value.some((c: any) => c.itemId === item.itemId)) {
    proxy.$modal.msgWarning('该物料已在消耗列表中')
    return
  }
  consumeList.value.push({
    itemId: item.itemId,
    itemCode: item.itemCode || '',
    itemName: item.itemName || '',
    quantity: 0,
    batchCode: '',
    sourceType: 'OTHER',
    sourceLabel: '其他',
  })
}

function consumeSourceTagType(sourceType?: string) {
  if (sourceType === 'PROCESS_BOM') return 'success'
  if (sourceType === 'ROUTE_BOM') return 'warning'
  if (sourceType === 'PRODUCT_BOM') return 'info'
  if (sourceType === 'PRODUCT_ITEM') return ''
  return 'info'
}

function handleDeleteConsume(index: number) {
  consumeList.value.splice(index, 1)
}

// ==================== 退料管理（Tab3） ====================
// 退料物料只能从本工单物料消耗中选，保证能取到领料单与物料主单位
const consumeItemOptions = computed(() => consumeList.value.filter((c: any) => c.itemId))
// 报工扩展属性（收袋工/工时/件数等）与工序参数分开渲染
const feedbackExtParams = computed(() => paramList.value.filter(p => p.paramGroup === 'FEEDBACK_EXT'))
const processParams = computed(() => paramList.value.filter(p => p.paramGroup !== 'FEEDBACK_EXT'))

function onReturnItemChange(row: ReturnItem) {
  const c = consumeList.value.find((x: any) => x.itemId === row.itemId)
  if (c) {
    row.itemCode = c.itemCode
    row.itemName = c.itemName
  }
}

function handleAddReturn() {
  returnList.value.push({
    itemId: null,
    itemCode: '',
    itemName: '',
    quantityRt: 0,
    batchCode: '',
  })
}

function handleDeleteReturn(index: number) {
  returnList.value.splice(index, 1)
}

/** 报工行「入库」入口：带出工单/工序/报工打开生产入库单 */
function handleReceipt(row: any) {
  if (!row || !row.recordId) return
  getReceiptDraft(row.recordId).then((res: any) => {
    const d = res.data || {}
    router.push({
      path: '/mes/wm/item_recpt',
      query: {
        autoCreate: '1',
        workorderId: d.workorderId,
        workorderCode: d.workorderCode,
        processId: d.processId,
        processCode: d.processCode,
        feedbackId: d.feedbackId,
      },
    })
  }).catch(() => {})
}

/** 根据工单ID从后端获取默认物料消耗（新增报工时预填） */
async function fetchConsumeDefaults(workorderId: number | null, processId?: number | null) {
  if (!workorderId) return
  try {
    const response: any = await getConsumeDefaults(workorderId, processId)
    const data = response.data || response || []
    if (Array.isArray(data)) {
      consumeList.value = data.map((item: any) => ({
        consumeId: item.consumeId,
        feedbackId: item.feedbackId,
        itemId: item.itemId ?? null,
        itemCode: item.itemCode ?? '',
        itemName: item.itemName ?? '',
        quantity: Number(item.quantity ?? 0),
        batchCode: item.batchCode ?? '',
        sourceType: item.sourceType ?? 'OTHER',
        sourceLabel: item.sourceLabel ?? '其他',
        workorderId: item.workorderId ?? workorderId,
      }))
    }
  } catch {
    // 物料消耗默认查询失败，保持现有列表
  }
}

// ==================== 弹窗操作 ====================
function cancel() {
  open.value = false
  reset()
}

function reset() {
  form.recordId = null
  form.feedbackCode = null
  form.feedbackType = 'INTERNAL'
  form.taskId = null
  form.workorderId = null
  form.workorderName = null
  form.cardId = null
  cardOptions.value = []
  form.processId = null
  form.processName = null
  form.workstationId = null
  form.workstationName = null
  form.itemId = null
  form.itemName = null
  form.routeId = null
  form.inputUnitCode = null
  form.inputUnitName = null
  form.outputUnitCode = null
  form.outputUnitName = null
  form.rtIssueId = null
  form.rtIssueCode = null
  form.completeFlag = 'N'
  form.completeReason = null
  processIsProductionEnd.value = 'N'
  form.quantityInput = null
  form.quantityFeedback = 0
  form.quantityQualified = 0
  form.quantityUnqualified = 0
  form.quantityLaborScrap = 0
  form.quantityMaterialScrap = 0
  form.quantityUncheck = 0
  form.feedbackChannel = 'PC'
  form.userName = null
  form.lotNumber = null
  form.feedbackTime = null
  form.remark = null
  // 编辑/查看时 Object.assign 会把后端返回的 status 挂进 form，必须删掉，否则新增提交携带残留状态
  delete form.status
  consumeList.value = []
  returnList.value = []
  paramList.value = []
  // 不能用 resetForm/resetFields：它会把字段恢复成弹窗首次挂载时捕获的"初始值"，
  // 若首次打开的是修改弹窗，编辑值会被当成初始值恢复，污染新增表单
  formRef.value?.clearValidate()
}

function handleAdd() {
  reset()
  loadPersonOptions()
  open.value = true
  title.value = '新增报工'
  optType.value = 'add'
  // 操作工默认当前登录人、报工时间默认当前时间，新增时不允许选择
  form.userName = userStore.name || userStore.nickName || null
  form.feedbackTime = proxy.parseTime(new Date(), '{y}-{m}-{d} {h}:{i}:{s}')
  form.lotNumber = null
  // 自动生成报工编码，避免用户忘记点击生成按钮
  generateFeedbackCode()
}

// ==================== 修改痕迹 ====================
function handleViewChanges(row: any) {
  if (!row || !row.recordId) return
  changeFeedbackCode.value = row.feedbackCode || ''
  changeList.value = []
  changeOpen.value = true
  changeLoading.value = true
  getFeedbackChanges({ feedbackId: row.recordId }).then((res: any) => {
    changeList.value = res.data || []
  }).finally(() => {
    changeLoading.value = false
  })
}

function handleView(row: any) {
  reset()
  loadPersonOptions()
  const recordId = row.recordId || ids.value[0]
  getFeedback(recordId).then((response: any) => {
    Object.assign(form, response.data)
    // 回填物料消耗列表（如果后端返回了 consumeList）
    if (response.data.consumeList) {
      consumeList.value = response.data.consumeList
    }
    // 回填工序参数列表（如果后端返回了 paramList）
    if (response.data.paramList) {
      paramList.value = response.data.paramList.map((p: any) => ({
        templateId: p.templateId,
        workorderParamId: p.workorderParamId,
        paramName: p.paramName || '',
        paramGroup: p.paramGroup || '',
        paramType: p.paramType || '',
        enumValues: p.enumValues || '',
        unit: p.unit || '',
        minValue: p.minValue,
        maxValue: p.maxValue,
        actualValue: p.actualValue || '',
        actualUserId: p.actualUserId ?? null,
        isDeviation: p.isDeviation,
      }))
      syncPersonSelections()
    }
    if (response.data.returnList) {
      returnList.value = response.data.returnList.map((r: any) => ({
        itemId: r.itemId,
        itemCode: r.itemCode || '',
        itemName: r.itemName || '',
        quantityRt: Number(r.quantityRt || 0),
        batchCode: r.batchCode || '',
      }))
    }
    loadProcessConfig(form.routeId, form.processId)
    open.value = true
    title.value = '查看报工'
    optType.value = 'view'
  })
}

function handleUpdate(row?: any) {
  reset()
  loadPersonOptions()
  const recordId = row ? row.recordId : ids.value[0]
  getFeedback(recordId).then((response: any) => {
    Object.assign(form, response.data)
    // 回填物料消耗列表（如果后端返回了 consumeList）
    if (response.data.consumeList) {
      consumeList.value = response.data.consumeList
    }
    // 回填工序参数列表（如果后端返回了 paramList）
    if (response.data.paramList) {
      paramList.value = response.data.paramList.map((p: any) => ({
        templateId: p.templateId,
        workorderParamId: p.workorderParamId,
        paramName: p.paramName || '',
        paramGroup: p.paramGroup || '',
        paramType: p.paramType || '',
        enumValues: p.enumValues || '',
        unit: p.unit || '',
        minValue: p.minValue,
        maxValue: p.maxValue,
        actualValue: p.actualValue || '',
        actualUserId: p.actualUserId ?? null,
        isDeviation: p.isDeviation,
      }))
      syncPersonSelections()
    }
    if (response.data.returnList) {
      returnList.value = response.data.returnList.map((r: any) => ({
        itemId: r.itemId,
        itemCode: r.itemCode || '',
        itemName: r.itemName || '',
        quantityRt: Number(r.quantityRt || 0),
        batchCode: r.batchCode || '',
      }))
    }
    loadProcessConfig(form.routeId, form.processId)
    open.value = true
    title.value = '修改报工'
    optType.value = 'edit'
  })
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (valid) {
      // 将物料消耗列表和工序参数列表合并到表单数据
      const submitData = {
        ...form,
        consumeList: consumeList.value.filter((c: any) => c.itemId && Number(c.quantity) > 0),
        returnList: returnList.value,
        paramList: paramList.value,
      }
      if (form.recordId != null) {
        updateFeedback(submitData).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          open.value = false
          getList()
        })
      } else {
        addFeedback(submitData).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          open.value = false
          getList()
        }).catch((e: any) => {
          const msg = e?.message || e?.msg || ''
          if (msg.includes('尚未领料')) {
            proxy.$modal.confirm('该工序尚未领料，是否前往领料？').then(() => {
              router.push({ path: '/mes/wm/issue', query: {
                workorderId: form.workorderId,
                taskId: form.taskId,
                processId: form.processId,
                autoCreate: '1'
              } })
            }).catch(() => {})
            return
          }
          if (msg.includes('超过任务计划数量') || msg.includes('超报原因')) {
            proxy.$prompt('累计报工已超过任务计划量，请填写超报原因', '超报授权', {
              inputPattern: /\S{2,}/,
              inputErrorMessage: '超报原因至少 2 个字'
            }).then(({ value }: any) => {
              addFeedback({ ...submitData, overReason: value }).then(() => {
                proxy.$modal.msgSuccess('新增成功')
                open.value = false
                getList()
              })
            }).catch(() => {})
          }
        })
      }
    }
  })
}

// ==================== 确认 / 审核 ====================
function handleConfirm(row: any) {
  proxy.$modal.confirm(`确认报工"${row.feedbackCode}"？确认后不可随意修改。`).then(() => {
    confirmFeedback(row.recordId).then(() => { proxy.$modal.msgSuccess('已确认'); getList() }).catch(() => {})
  }).catch(() => {})
}
function handleAudit(row: any) {
  proxy.$modal.confirm(`审核通过报工"${row.feedbackCode}"？`).then(() => {
    auditFeedback(row.recordId).then(() => { proxy.$modal.msgSuccess('已审核'); getList() }).catch(() => {})
  }).catch(() => {})
}

// 批量流转动作：尽力执行，失败明细用 alert 列出（复用 wm/issue 已跑顺的模式）
const actBatch = (api: any, verb: string, expectStatus: string) => {
  if (!ids.value.length) return
  proxy.$modal.confirm(`确认对选中的 ${ids.value.length} 条报工执行「${verb}」？状态不是"${expectStatus}"的记录将被跳过并提示。`)
    .then(() => api([...ids.value]).then((res: any) => {
      const r = res.data || {}
      const ok = r.successCount ?? 0, fail = r.failedCount ?? 0
      const msg = `${verb}完成:成功 ${ok} 条` + (fail ? `,失败 ${fail} 条` : '')
      if (fail === 0) proxy.$modal.msgSuccess(msg)
      else if (ok === 0) proxy.$modal.msgError(msg)
      else proxy.$modal.msgWarning(msg)
      if (fail && r.failures?.length) {
        const lines = r.failures.map((f: any) => `· ${f.feedbackCode || f.recordId}:${f.reason}`).join('\n')
        proxy.$modal.alertError(`${verb}失败明细(${fail} 条):\n\n${lines}`)
      }
      getList()
    })).catch(() => {})
}
function handleBatchConfirm() { actBatch(batchConfirmFeedback, '确认', '待确认') }
function handleBatchAudit()   { actBatch(batchAuditFeedback,   '审核', '已确认') }

// ==================== 删除 / 导出 ====================
function handleDelete(row?: any) {
  const recordIds = row ? row.recordId : ids.value.join(',')
  proxy.$modal.confirm('是否确认删除报工记录编号为 "' + recordIds + '" 的数据项？').then(() => {
    return delFeedback(recordIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

function handleExport() {
  proxy.download('/mes/pro/feedback/export', {
    ...queryParams,
  }, `feedback_${new Date().getTime()}.xlsx`)
}

// ==================== 初始化 ====================
// 首页待办跳转：按状态过滤
const q = route.query
if (q.status) queryParams.status = q.status
getList()
// 工单看板「报工编码」入口：自动打开只读详情
if (q.openId) handleView({ recordId: Number(q.openId) })
// 看板「报工」入口：自动打开新增报工并带入指定工序任务
if (q.add === '1' && q.taskId) {
  handleAdd()
  getTask(Number(q.taskId)).then((r: any) => {
    if (r.data) onTaskSelected(r.data)
  }).catch(() => {})
  router.replace({ path: route.path, query: {} })
}
</script>

<style scoped>
.feedback-body {
  max-height: 68vh;
  overflow-y: auto;
  padding-right: 12px;
}
.feedback-section + .feedback-section {
  margin-top: 8px;
  border-top: 1px solid #ebeef5;
  padding-top: 8px;
}
.section-title {
  margin: 16px 0 12px;
  padding-left: 8px;
  border-left: 3px solid #409eff;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}
.feedback-section:first-child .section-title {
  margin-top: 0;
}
:deep(.el-form-item__label) {
  padding-right: 16px !important;
}
</style>
