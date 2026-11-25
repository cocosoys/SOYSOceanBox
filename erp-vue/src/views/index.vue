<template>
  <div class="app-container home">
    <el-row :gutter="20">
      <el-col :sm="24" :lg="16" style="padding-left: 20px">
        <h2>SOYSOceanBox · 海洋宝箱 管理台</h2>
        <p>
          欢迎回来，<b>{{ nickName || name }}</b>。这里是海洋宝箱插件的 ERP 管理界面，
          提供礼包（奖池）配置、每池抽奖规则、抽奖记录与运行日志的统一管理。
        </p>
      </el-col>
      <el-col :sm="24" :lg="8">
        <el-card shadow="hover" style="margin-top: 20px">
          <div slot="header"><b>快捷入口</b></div>
          <div style="line-height: 2.4">
            <el-button type="primary" size="mini" plain icon="el-icon-present" @click="go(moduleRoot + '/pools')">礼包列表</el-button>
            <el-button type="warning" size="mini" plain icon="el-icon-setting" @click="go(moduleRoot + '/config-group/config')">核心配置</el-button>
            <el-button type="info" size="mini" plain icon="el-icon-document" @click="go(moduleRoot + '/logs')">抽奖日志</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'
import soysContext from '@/soys/context'
export default {
  name: 'Index',
  data() {
    return { moduleRoot: soysContext.moduleRoot }
  },
  computed: {
    ...mapGetters(['name', 'nickName'])
  },
  methods: {
    go(path) {
      // wujie 模式：通知主应用跳；直接访问：子应用自己 router.push
      if (window.__POWERED_BY_WUJIE__ && window.$wujie && window.$wujie.bus) {
        window.$wujie.bus.$emit('router-push', path)
      } else {
        this.$router.push(path)
      }
    }
  }
}
</script>
