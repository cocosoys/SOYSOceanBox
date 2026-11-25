<template>
  <config-layout title="核心配置" file="config.yml" :help-map="helpMap" :dirty="dirty"
                 :loading="loading" :saving="saving" @reload="reload" @save="save">

    <!-- ready 守卫：首次渲染 model 尚为空、或个别节点缺失时，先不渲染深链表单，避免 TypeError 白屏 -->
    <div v-if="ready">
    <!-- ============ 通用 ============ -->
    <el-card shadow="never" class="mb">
      <div slot="header">通用 (general)</div>
      <el-form label-width="170px" size="small">
        <el-form-item label="调试模式">
          <el-switch v-model="model.general.debug" />
          <div class="hint">打印更详细的排障日志，生产环境保持 false。</div>
        </el-form-item>
        <el-form-item label="语言标识">
          <el-input v-model="model.general.language" style="width:200px" />
          <div class="hint">对应 language/&lt;language&gt;.yml，内置 zh_CN。</div>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- ============ 存储 ============ -->
    <el-card shadow="never" class="mb">
      <div slot="header">存储 (storage)</div>
      <el-form label-width="170px" size="small">
        <el-divider content-position="left">YAML 后端（默认启用，零依赖）</el-divider>
        <el-form-item label="启用 YAML">
          <el-switch v-model="model.storage.backends.yaml.enabled" />
        </el-form-item>
        <el-form-item label="文件路径">
          <el-input v-model="model.storage.backends.yaml.file" style="width:280px" />
        </el-form-item>
        <el-form-item label="保存时备份">
          <el-switch v-model="model.storage.backends.yaml['backup-on-save']" />
        </el-form-item>

        <el-divider content-position="left">SQLite 后端（默认禁用）</el-divider>
        <el-form-item label="启用 SQLite">
          <el-switch v-model="model.storage.backends.sqlite.enabled" />
        </el-form-item>
        <el-form-item label="数据库文件">
          <el-input v-model="model.storage.backends.sqlite.file" style="width:280px" />
        </el-form-item>
        <el-form-item label="表前缀">
          <el-input v-model="model.storage.backends.sqlite['table-prefix']" style="width:200px" />
        </el-form-item>

        <el-divider content-position="left">MySQL 后端（启用后成为主存储）</el-divider>
        <el-form-item label="启用 MySQL">
          <el-switch v-model="model.storage.backends.mysql.enabled" />
          <div class="hint">优先级 MYSQL &gt; SQLITE &gt; YAML，启用后自动成为主存储。</div>
        </el-form-item>
        <el-form-item label="JDBC URL">
          <el-input v-model="model.storage.backends.mysql.url" />
        </el-form-item>
        <el-form-item label="用户名 / 密码">
          <el-input v-model="model.storage.backends.mysql.username" style="width:160px" />
          <el-input v-model="model.storage.backends.mysql.password" show-password style="width:160px" class="ml" />
        </el-form-item>
        <el-form-item label="表前缀">
          <el-input v-model="model.storage.backends.mysql['table-prefix']" style="width:200px" />
        </el-form-item>
        <el-form-item label="连接保活间隔（秒）">
          <el-input-number v-model="model.storage.backends.mysql['keepalive-interval']" :min="0" controls-position="right" />
        </el-form-item>

        <el-divider content-position="left">跨服与镜像</el-divider>
        <el-form-item label="跨服数据同步">
          <el-switch v-model="model.storage['cross-server']" />
          <div class="hint">所有实例的 mysql 必须启用并指向同一库，MySQL 自动成为主存储。</div>
        </el-form-item>
        <el-form-item label="启用写入镜像">
          <el-switch v-model="model.storage.mirror.enabled" />
          <div class="hint">主存储写成功后同步到其余启用的辅助存储（热备份/降级）。</div>
        </el-form-item>
        <el-form-item label="异步镜像">
          <el-switch v-model="model.storage.mirror.async" />
        </el-form-item>
        <el-form-item label="启动时全量同步">
          <el-switch v-model="model.storage.mirror['sync-on-startup']" />
        </el-form-item>
      </el-form>
    </el-card>

    <!-- ============ 占位符 ============ -->
    <el-card shadow="never" class="mb">
      <div slot="header">占位符 (placeholder)</div>
      <el-form label-width="170px" size="small">
        <el-form-item label="无待领取文案">
          <el-input v-model="model.placeholder['no-pending']" style="width:280px" />
        </el-form-item>
        <el-form-item label="日期格式">
          <el-input v-model="model.placeholder['date-format']" style="width:200px" />
          <div class="hint">SimpleDateFormat 模式，如 yyyy-MM-dd HH:mm。</div>
        </el-form-item>
      </el-form>
    </el-card>
    </div>
    <el-empty v-else description="配置加载中…" />

  </config-layout>
</template>

<script>
import configPage from './mixins/configPage'
import ConfigLayout from './components/ConfigLayout.vue'

export default {
  name: 'OceanBoxConfigEdit',
  mixins: [configPage],
  components: { ConfigLayout },
  data() {
    return {
      ready: false,
      fileId: 'config',
      helpMap: {
        '调试模式': 'general.debug：打印更详细的排障日志，生产环境保持 false。',
        '语言标识': 'general.language：消息语言文件标识，对应 language/<language>.yml，内置 zh_CN。',
        '启用 YAML': 'YAML 后端（默认启用，零依赖），玩家抽奖记录写入 data/players.yml，适合单机小数据量。',
        '文件路径': 'YAML 数据文件相对插件数据目录的路径。',
        '保存时备份': '每次保存前备份旧文件。',
        '启用 SQLite': 'SQLite 后端，1.12.2 服务端自带驱动直接可用，适合中等数据量。',
        '数据库文件': 'SQLite 数据库文件相对路径，默认 data/players.db。',
        '启用 MySQL': 'MySQL 后端，优先级最高（MYSQL > SQLITE > YAML），启用后自动成为主存储。',
        'JDBC URL': '通过 url 直接建立连接，无需拆分 host/port/database，含编码与时区参数。',
        '用户名 / 密码': 'MySQL 登录凭据。',
        '表前缀': '同一库多插件共用时区分表名。',
        '连接保活间隔（秒）': '连接保活探测间隔，0 关闭。',
        '跨服数据同步': '多实例共享同一份抽奖数据；所有实例 mysql 需启用并指向同一库。',
        '启用写入镜像': '主存储写成功后同步到其余启用的辅助存储，作为热备份/降级方案。',
        '异步镜像': '镜像写入是否异步执行，避免阻塞主线程。',
        '启动时全量同步': '启动时把主存储全量覆盖同步到辅助存储（primary -> secondary）。',
        '无待领取文案': 'PlaceholderAPI 变量 %soysoceanbox_pending% 在玩家无待领取奖励时的显示文案。',
        '日期格式': 'PlaceholderAPI 时间戳变量的 SimpleDateFormat 模式。'
      }
    }
  },
  watch: {
    // mixin 的 load()/reload() 会整体替换 model，Vue 2 对嵌套属性赋值不触发本 watch，
    // 因此这里只由「加载完成」触发：补齐对象链后按补齐结果重新定格 original，
    // 避免 ensureSkeleton 的注入被误判为「有未保存改动」，且不影响后续编辑的 dirty 判定。
    model(d) {
      if (d && typeof d === 'object') {
        this.ensureSkeleton(d)
        this.original = JSON.stringify(d)
        this.ready = true
      }
    }
  },
  methods: {
    // 只保证模板深链访问到的对象链存在，不臆造标量值；升级后缺节也能正常显示并可补录。
    // 用 $set 补齐，使新增节点在 Vue 2 下同样是响应式的（文档模板用直接赋值会漏掉响应式）。
    ensureSkeleton(d) {
      const ensure = (parent, key) => {
        if (!parent[key] || typeof parent[key] !== 'object') this.$set(parent, key, {})
        return parent[key]
      }
      ensure(d, 'general')
      const storage = ensure(d, 'storage')
      const backends = ensure(storage, 'backends')
      ensure(backends, 'yaml')
      ensure(backends, 'sqlite')
      ensure(backends, 'mysql')
      ensure(storage, 'mirror')
      ensure(d, 'placeholder')
    }
  }
}
</script>

<style scoped>
.mb { margin-bottom: 14px; }
.hint { font-size: 12px; color: #a8abb2; line-height: 1.5; }
.ml { margin-left: 10px; }
</style>
