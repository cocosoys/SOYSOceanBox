<template>
  <el-dialog :title="'抽奖规则 · ' + pool" :visible.sync="visible" width="660px" append-to-body>
    <el-form :model="rules" label-width="140px" size="small" v-loading="loading">
      <el-tabs v-model="tab">

        <!-- ===== 冷却与消耗 ===== -->
        <el-tab-pane label="冷却与消耗" name="base">
          <el-form-item label="抽奖冷却（秒）">
            <el-input-number v-model="rules.cooldownSeconds" :min="0" :max="86400" controls-position="right"/>
            <span class="tip">两次抽奖最小间隔，0 = 无冷却（仅本奖池）</span>
          </el-form-item>
          <el-form-item label="启用消耗">
            <el-switch v-model="rules.costEnabled"/>
            <span class="tip">关闭后本奖池免费抽取，不影响其他奖池</span>
          </el-form-item>
          <el-form-item v-if="rules.costEnabled" label="消耗类型">
            <el-radio-group v-model="rules.costType">
              <el-radio label="money">金币（Vault）</el-radio>
              <el-radio label="points">点券（PlayerPoints）</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="rules.costEnabled" label="每次消耗量">
            <el-input-number v-model="rules.costAmount" :min="0" :step="100" controls-position="right"/>
          </el-form-item>
        </el-tab-pane>

        <!-- ===== 条件与限额 ===== -->
        <el-tab-pane label="条件与限额" name="limit">
          <el-divider content-position="left">前置条件（三项留空即为无限制）</el-divider>
          <el-form-item label="所需权限节点">
            <el-input v-model="rules.requirePermission" placeholder="如 soysoceanbox.vip，留空 = 不限制"/>
          </el-form-item>
          <el-form-item label="所需经验等级">
            <el-input-number v-model="rules.requireLevel" :min="0" controls-position="right"/>
            <span class="tip">0 = 不限制</span>
          </el-form-item>
          <el-form-item label="所需物品">
            <el-input v-model="rules.requireMaterial" placeholder="材质名，如 DIAMOND；留空 = 不限制" style="width:58%"/>
            <el-input-number v-model="rules.requireAmount" :min="1" controls-position="right"/>
          </el-form-item>

          <el-divider content-position="left">每日上限</el-divider>
          <el-form-item label="启用每日上限">
            <el-switch v-model="rules.dailyLimitEnabled"/>
          </el-form-item>
          <el-form-item v-if="rules.dailyLimitEnabled" label="每日次数">
            <el-input-number v-model="rules.dailyLimitAmount" :min="0" controls-position="right"/>
            <span class="tip">仅统计本奖池</span>
          </el-form-item>

          <el-divider content-position="left">每周上限</el-divider>
          <el-form-item label="启用每周上限">
            <el-switch v-model="rules.weeklyLimitEnabled"/>
          </el-form-item>
          <el-form-item v-if="rules.weeklyLimitEnabled" label="每周次数">
            <el-input-number v-model="rules.weeklyLimitAmount" :min="0" controls-position="right"/>
            <span class="tip">仅统计本奖池</span>
          </el-form-item>
        </el-tab-pane>

        <!-- ===== 保底与广播 ===== -->
        <el-tab-pane label="保底与广播" name="pity">
          <el-form-item label="启用保底">
            <el-switch v-model="rules.pityEnabled"/>
            <span class="tip">保底进度按本奖池独立累计</span>
          </el-form-item>
          <el-form-item v-if="rules.pityEnabled" label="保底触发次数">
            <el-input-number v-model="rules.pityAfter" :min="1" controls-position="right"/>
            <span class="tip">连续未中保底奖项达到该次数后，下次强制中保底奖项</span>
          </el-form-item>
          <el-form-item v-if="rules.pityEnabled" label="保底奖项">
            <div class="pity-list">
              <div v-for="(e, i) in rules.pityPool" :key="i" class="pity-row">
                <el-select v-model="e.id" filterable placeholder="选择本池奖项" style="width:210px">
                  <el-option v-for="r in rewards" :key="r.id" :label="(r.display || r.id)" :value="r.id"/>
                </el-select>
                <span class="tip">权重</span>
                <el-input-number v-model="e.weight" :min="1" controls-position="right" style="width:110px"/>
                <el-button type="text" icon="el-icon-delete" @click="rules.pityPool.splice(i, 1)"/>
              </div>
              <el-button size="mini" icon="el-icon-plus" @click="addPity">添加保底奖项</el-button>
              <div class="tip block">只能选本奖池的奖项；同一奖项也可再出现在普通抽取中。</div>
            </div>
          </el-form-item>

          <el-divider content-position="left">全服广播</el-divider>
          <el-form-item label="中奖广播">
            <el-switch v-model="rules.broadcastEnabled"/>
          </el-form-item>
          <el-form-item v-if="rules.broadcastEnabled" label="广播权重阈值">
            <el-input-number v-model="rules.broadcastBelowWeight" :min="0" :max="100000" controls-position="right"/>
            <span class="tip">仅权重 ≤ 该值的稀有奖项广播，0 = 全部广播</span>
          </el-form-item>
        </el-tab-pane>

      </el-tabs>
    </el-form>

    <div slot="footer">
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" @click="save">保存规则</el-button>
    </div>
  </el-dialog>
</template>

<script>
import { getPool, savePoolConfig } from '@/api/oceanbox'

/** 规则默认值：与后端 PoolRulesVO 的默认一致。 */
const EMPTY = () => ({
  cooldownSeconds: 3,
  costEnabled: false,
  costType: 'points',
  costAmount: 0,
  requirePermission: '',
  requireLevel: 0,
  requireMaterial: '',
  requireAmount: 1,
  dailyLimitEnabled: false,
  dailyLimitAmount: 0,
  weeklyLimitEnabled: false,
  weeklyLimitAmount: 0,
  pityEnabled: false,
  pityAfter: 50,
  pityPool: [],
  broadcastEnabled: false,
  broadcastBelowWeight: 0
})

export default {
  name: 'PoolRulesDialog',
  props: {
    visible: { type: Boolean, default: false },
    pool: { type: String, default: '' }
  },
  data() {
    return {
      tab: 'base',
      loading: false,
      rules: EMPTY(),
      rewards: []
    }
  },
  watch: {
    visible(v) {
      if (v) {
        this.load()
      }
    }
  },
  methods: {
    load() {
      if (!this.pool) {
        return
      }
      this.loading = true
      this.tab = 'base'
      getPool(this.pool).then(res => {
        const d = res.data || {}
        this.rewards = d.rewards || []
        const r = d.rules || {}
        // 后端返回扁平规则，直接铺到表单；保底池复制一份供编辑
        this.rules = Object.assign(EMPTY(), r, {
          pityPool: (r.pityPool || []).map(e => ({ id: e.id, weight: e.weight || 1 }))
        })
      }).finally(() => {
        this.loading = false
      })
    },
    addPity() {
      if (!Array.isArray(this.rules.pityPool)) {
        this.$set(this.rules, 'pityPool', [])
      }
      this.rules.pityPool.push({ id: '', weight: 1 })
    },
    save() {
      const payload = Object.assign({}, this.rules)
      // 丢掉未选奖项的空行，避免写出无效 id
      payload.pityPool = (payload.pityPool || []).filter(e => e && e.id)
      savePoolConfig(this.pool, { rules: payload }).then(res => {
        this.$message.success(res.msg)
        this.visible = false
        this.$emit('saved')
      })
    }
  }
}
</script>

<style scoped>
.tip { margin-left: 8px; font-size: 12px; color: #909399; }
.tip.block { display: block; margin: 6px 0 0; }
.pity-row { display: flex; align-items: center; margin-bottom: 6px; }
.pity-list { width: 100%; }
</style>
