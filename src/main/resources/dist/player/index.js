/* ============================================================================
 * SOYSOceanBox 用户页（深海潮汐版）
 *  - Hero（宝箱主视觉 + 经济/次数占位 + 徽章）
 *  - 首池大卡 + 其余双列小卡、圆形气泡奖励槽
 *  - 左下悬浮「待领取」水晶球、右侧电梯、稀有度图例
 *  - 抽奖三段式动画（蓄力 / 流星粒子 / 翻面揭示）
 * 依赖 app.js 暴露的 window.MC（像素图标 / renderSlot / api）
 * 接口：/view/pools、/player/state、/player/draw/{pool}、/player/claim
 * ========================================================================== */
(function () {
  'use strict';

  /* ---------- 由 8x8 图案放大生成 16x16 方块纹理 ---------- */
  function blockIcon(pat) {
    const m = [];
    pat.forEach(function (r) {
      const row = r.split('').flatMap(function (ch) { return [ch, ch]; }).join('');
      m.push(row, row);
    });
    return m;
  }

  Object.assign(MC.ICONS, {
    DIAMOND_BLOCK: blockIcon([
      'D2DDD2DD', '2DD2DD2D', 'D2DDD2DD', 'DDDDDDDD',
      'DD22DD22', 'D2DD2DD2', 'DD22DD22', 'DDDDDDDD'
    ]),
    EMERALD_BLOCK: blockIcon([
      'E2EEE2EE', '2EE2EE2E', 'E2EEE2EE', 'EEEEEEEE',
      'EE22EE22', 'E2EE2EE2', 'EE22EE22', 'EEEEEEEE'
    ]),
    GOLD_BLOCK: blockIcon([
      'G2GGG2GG', '2GG2GG2G', 'G2GGG2GG', 'GGGGGGGG',
      'GG22GG22', 'G2GG2GG2', 'GG22GG22', 'GGGGGGGG'
    ]),
    IRON_BLOCK: blockIcon([
      'S2SSS2SS', '2SS2SS2S', 'S2SSS2SS', 'SSSSSSSS',
      'SS22SS22', 'S2SS2SS2', 'SS22SS22', 'SSSSSSSS'
    ])
  });

  /* ---------- 深海定制图标（内联 SVG，离线可用，不替换真实发放材质） ----------
   * 映射优先级：
   *   1) 奖励对象显式 icon 字段（预留，后端/配置可扩展）命中图标 key；
   *   2) MONEY / POINTS 类型 → 金币 / 点券水晶；
   *   3) display/name/id/material/command 文本命中海洋关键词
   *      （珊瑚 coral、珍珠 pearl、贝壳 shell、海星 star、三叉戟 trident、金币 coin）；
   *   4) 未命中返回 null，回退 app.js 的原版像素物品图标（真实物品就该显示真实材质）。
   */
  /* 定制道具：16-bit 像素 PNG（已抠底、缩至 320px）；点券水晶保留内联 SVG。 */
  var OCEAN_IMG = {
    coral: 'assets/icon-coral.png',
    pearl: 'assets/icon-pearl.png',
    shell: 'assets/icon-shell.png',
    star: 'assets/icon-star.png',
    coin: 'assets/icon-coin.png',
    trident: 'assets/icon-trident.png'
  };
  var OCEAN_SVG = {
    point: '<svg viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg">'
      + '<defs><linearGradient id="ocPoint" x1="0" y1="0" x2="0" y2="1">'
      + '<stop offset="0" stop-color="#c6f8ff"/><stop offset=".5" stop-color="#46b6ff"/><stop offset="1" stop-color="#274fc0"/>'
      + '</linearGradient></defs>'
      + '<path d="M32 7.5 48.5 24 32 56.5 15.5 24Z" fill="url(#ocPoint)" stroke="#163d86" stroke-width="3" stroke-linejoin="round"/>'
      + '<path d="M32 7.5V56.5M15.5 24h33" stroke="#dff7ff" stroke-width="2" opacity=".65"/>'
      + '<path d="M32 7.5 23.5 24 32 56.5Z" fill="#ffffff" opacity=".18"/>'
      + '<ellipse cx="26" cy="18" rx="3.4" ry="2.2" fill="#ffffff" opacity=".8" transform="rotate(-30 26 18)"/></svg>'
  };

  /* 依据奖励定义解析定制图标 key；未命中返回 null（回退原版材质图标）。 */
  function oceanKey(r) {
    if (!r) return null;
    if (r.icon && (OCEAN_IMG[r.icon] || OCEAN_SVG[r.icon])) return r.icon;
    var t = String(r.type || '').toUpperCase();
    if (t === 'MONEY') return 'coin';
    if (t === 'POINTS') return 'point';
    var txt = [r.display, r.name, r.id, r.material, r.command].join(' ').toLowerCase();
    if (/珊瑚|coral/.test(txt)) return 'coral';
    if (/珍珠|pearl/.test(txt)) return 'pearl';
    if (/贝壳|扇贝|shell|scallop|clam/.test(txt)) return 'shell';
    if (/海星|starfish/.test(txt)) return 'star';
    if (/三叉戟|trident/.test(txt)) return 'trident';
    if (/金币|coin|gold_ingot|gold_nugget|gold_block/.test(txt)) return 'coin';
    if (/点券|points?/.test(txt)) return 'point';
    return null;
  }
  function oceanIconHtml(r) {
    var k = oceanKey(r);
    if (!k) return null;
    if (OCEAN_IMG[k]) {
      return '<img class="ocean-img" src="' + OCEAN_IMG[k] + '" alt="" draggable="false">';
    }
    return OCEAN_SVG[k] || null;
  }
  /* renderSlot 内部固定调用 app.js 的 resolveIcon，这里在生成 DOM 后覆盖 .px 内容，
     不改动共享库 app.js；tooltip / 数量角标 / 稀有度描边均保留。
     同时按道具主题给气泡加 tone-* 描边色。 */
  function applyOceanIcon(slotEl, r) {
    var k = oceanKey(r);
    var html = k ? oceanIconHtml(r) : null;
    if (html && slotEl) {
      var px = slotEl.querySelector('.px');
      if (px) {
        px.innerHTML = html;
        slotEl.classList.add('ocean-slot', 'tone-' + k);
      }
    }
    return slotEl;
  }

  /* ---------- 小工具 ---------- */
  function esc(s) { return MC.escapeHtml(String(s == null ? '' : s)); }
  function decolor(s) { return (s == null ? '' : String(s)).replace(/&[0-9a-fk-or]/gi, ''); }
  function fmtNum(n) {
    n = Number(n) || 0;
    return String(Math.round(n * 100) / 100);
  }
  function labelType(t) {
    return { ITEM: '物品', COMMAND: '指令', MONEY: '金币', POINTS: '点券' }[t] || t;
  }
  function enchantsArray(en) {
    if (Array.isArray(en)) {
      return en.map(function (e) {
        return typeof e === 'string' ? e : (e.name || e.id) + ':' + (e.level || e.lvl || 1);
      });
    }
    if (en && typeof en === 'object') {
      return Object.keys(en).map(function (k) { return k + ':' + en[k]; });
    }
    return [];
  }
  function poolIcon(name) {
    const n = String(name || '').toLowerCase();
    if (n.indexOf('vip') >= 0) return MC.ICONS.NETHER_STAR;
    if (n.indexOf('fest') >= 0 || n.indexOf('holiday') >= 0) return MC.ICONS.GOLDEN_APPLE;
    if (n.indexOf('emerald') >= 0 || n.indexOf('珊瑚') >= 0) return MC.ICONS.EMERALD;
    if (n.indexOf('diamond') >= 0 || n.indexOf('深渊') >= 0 || n.indexOf('abyss') >= 0) return MC.ICONS.DIAMOND;
    return MC.ICONS.CHEST;
  }
  function pseudoMaterial(r) {
    const t = (r.type || 'ITEM').toUpperCase();
    if (t === 'ITEM') return r.material || 'BOOK';
    if (t === 'MONEY') return 'GOLD_INGOT';
    if (t === 'POINTS') return 'EXPERIENCE_BOTTLE';
    if (t === 'COMMAND') {
      const c = (r.command || '').toUpperCase();
      if (c.indexOf('EMERALD') >= 0) return 'EMERALD';
      if (c.indexOf('DIAMOND') >= 0) return 'DIAMOND';
      if (c.indexOf('GOLD') >= 0) return 'GOLD_INGOT';
      if (c.indexOf('IRON') >= 0) return 'IRON_INGOT';
      return 'BOOK';
    }
    return 'BOOK';
  }
  function slotItem(r, rarity) {
    const t = (r.type || 'ITEM').toUpperCase();
    const lore = [].concat(r.lore || []);
    lore.push('&8类型: ' + labelType(t) + ' &7· &8权重: ' + (r.weight || 1));
    if (rarity) lore.push('&8稀有度: ' + RARITY_LABEL[rarity]);
    return {
      material: pseudoMaterial(r),
      amount: r.amount,
      name: decolor(r.display) || decolor(r.name) || labelType(t),
      lore: lore,
      enchants: enchantsArray(r.enchants)
    };
  }

  /* 由权重占比推导稀有度（确定性、无需服务端额外字段） */
  var RARITY_LABEL = { common: '普通', uncommon: '优良', rare: '稀有', epic: '史诗', legendary: '传说' };
  var _RARITY_RANK = { common: 1, uncommon: 2, rare: 3, epic: 4, legendary: 5 };
  function rarityOf(r, pool) {
    const rs = (pool && pool.rewards) || [];
    const total = rs.reduce(function (a, x) { return a + (x.weight || 1); }, 0) || 1;
    const pct = ((r.weight || 1) / total) * 100;
    if (pct < 1.5) return 'legendary';
    if (pct < 4) return 'epic';
    if (pct < 10) return 'rare';
    if (pct < 25) return 'uncommon';
    return 'common';
  }

  /* ---------- 自有 toast ---------- */
  function showToast(msg, type) {
    const wrap = document.getElementById('toastWrap');
    const t = document.createElement('div');
    t.className = 'toast ' + (type || '');
    t.textContent = msg;
    wrap.appendChild(t);
    setTimeout(function () {
      t.style.opacity = '0'; t.style.transition = 'opacity .3s';
      setTimeout(function () { t.remove(); }, 320);
    }, 3000);
  }

  /* ---------- 状态 ---------- */
  var view = null, state = null, MOCK = false;

  /* ---------- 背景气泡 ---------- */
  function initBubbles() {
    const box = document.getElementById('seaBubbles');
    if (!box || box.childElementCount) return;
    for (let i = 0; i < 18; i++) {
      const b = document.createElement('span');
      b.className = 'bubble';
      const s = 6 + Math.random() * 18;
      b.style.left = (Math.random() * 100) + '%';
      b.style.width = s + 'px';
      b.style.height = s + 'px';
      b.style.animationDuration = (9 + Math.random() * 12) + 's';
      b.style.animationDelay = (-Math.random() * 12) + 's';
      box.appendChild(b);
    }
  }

  /* ---------- 顶部经济行：全部来自 /player/state 真实字段 ----------
   * money/points 缺失（未登录、未装经济插件或查询失败）显示 --；
   * 今日次数仅在 daily.enabled 且带 total 时显示「已用/上限」，
   * 未启用日限时显示「不限」，绝不使用演示数字。
   */
  function na() { return '<b style="opacity:.55">--</b>'; }
  function renderEconomy() {
    const el = document.getElementById('economyBar');
    if (!el) return;
    const money = (state && state.money != null)
      ? '<b class="eco-gold">' + fmtNum(state.money) + '</b>' : na();
    const points = (state && state.points != null)
      ? '<b class="eco-aqua">' + fmtNum(state.points) + '</b>' : na();

    let dailyHtml;
    const d = state && state.daily;
    if (!state) {
      dailyHtml = na();
    } else if (d && d.enabled) {
      if (d.total != null && d.total > 0 && d.remaining >= 0) {
        const used = Math.max(0, d.total - d.remaining);
        dailyHtml = '<b>' + used + '/' + d.total + '</b>';
      } else if (d.remaining >= 0) {
        dailyHtml = '<b>余 ' + d.remaining + '</b>';
      } else {
        dailyHtml = '<b>已开启</b>';
      }
    } else {
      // 日限未启用：真实语义为不限次数
      dailyHtml = '<b style="opacity:.75">不限</b>';
    }

    el.innerHTML =
      '<span>金币 ' + money + '</span>' +
      '<span class="sep">·</span>' +
      '<span>点券 ' + points + '</span>' +
      '<span class="sep">·</span>' +
      '<span>今日 ' + dailyHtml + '</span>';
  }

  /* ---------- 右上徽章：日（蓝钻盾） / 周（紫晶盾） / 保底（金锚章） ---------- */
  var BADGE_IMG = {
    daily: 'assets/badges/badge-diamond.png',
    weekly: 'assets/badges/badge-amethyst.png',
    pity: 'assets/badges/badge-anchor.png'
  };
  function renderBadges() {
    const box = document.getElementById('heroBadges');
    if (!box) return;
    const d = state && state.daily, w = state && state.weekly, p = state && state.pity;
    // 启用且 remaining>=0 显示真实剩余；未启用 / 离线 / 旧后端缺字段时显示「–」，
    // 不使用任何写死的演示数字。
    function badge(limit, label, withTotal) {
      const on = !!(limit && limit.enabled && limit.remaining >= 0);
      let title;
      if (on) {
        title = label + '：剩余 ' + limit.remaining + ' 次'
          + (withTotal && limit.total != null ? '（上限 ' + limit.total + '）' : '');
      } else if (limit && limit.enabled) {
        title = label + '：已启用';
      } else {
        title = label + '：未启用';
      }
      return { value: on ? String(limit.remaining) : '–', off: !on, title: title };
    }
    const items = [
      Object.assign({ cls: 'b-daily', kind: 'daily' }, badge(d, '每日上限', true)),
      Object.assign({ cls: 'b-weekly', kind: 'weekly' }, badge(w, '每周上限', true)),
      Object.assign({ cls: 'b-pity', kind: 'pity' }, badge(p, '保底进度', true))
    ];
    box.innerHTML = items.map(function (it) {
      return '<div class="h-badge ' + it.cls + '" title="' + esc(it.title) + '"'
        + (it.off ? ' style="opacity:.5;filter:grayscale(.45)"' : '') + '>'
        + '<img src="' + BADGE_IMG[it.kind] + '" alt="" draggable="false">'
        + '<span class="bv">' + it.value + '</span></div>';
    }).join('');
  }

  /* ---------- 玩家状态条 ---------- */
  function pendingCount() {
    if (!state) return 0;
    if (state.pendingCount != null) return state.pendingCount;
    return state.pending ? state.pending.length : 0;
  }
  function renderPlayerBar() {
    const bar = document.getElementById('playerBar');
    if (!bar) return;
    if (!state || !state.name) {
      bar.innerHTML = '<span class="pb-stat">未检测到游戏内身份，请在游戏内打开本页面（或加 ?mock=1 预览）。</span>';
      return;
    }
    bar.innerHTML =
      '<span class="pb-name">' + esc(state.name) + '</span>' +
      '<span class="pb-stat">当前海域 <b>' + esc(state.activePool || (view && view.defaultPool) || '-') + '</b></span>' +
      '<span class="pb-stat">累计打捞 <b>' + (state.totalDraws || 0) + '</b> 次</span>';
  }

  /* ---------- 左下待领取球 ---------- */
  function renderClaim() {
    const orb = document.getElementById('claimOrb');
    const cnt = document.getElementById('claimCount');
    if (!orb || !cnt) return;
    const pend = pendingCount();
    cnt.textContent = pend;
    orb.classList.toggle('has', pend > 0);
    orb.title = pend > 0 ? ('一键领取 ' + pend + ' 项奖励') : '暂无待领取奖励';
  }
  function bindClaim() {
    const orb = document.getElementById('claimOrb');
    if (!orb || orb._bound) return;
    orb._bound = true;
    orb.addEventListener('click', function () {
      if (pendingCount() > 0) claimAll();
      else showToast('当前没有待领取的奖励', '');
    });
  }

  /* ---------- 消耗 / 冷却（v7 起消耗按池独立） ---------- */
  function costOf(p) {
    if (p && typeof p.costEnabled === 'boolean') {
      if (!p.costEnabled) return null;
      return p.cost || { type: 'points', amount: 0 };
    }
    // 兼容旧后端全局字段
    if (view && view.costEnabled) return view.cost || null;
    return null;
  }
  function costLabel(c) {
    if (!c) return '免费打捞';
    return fmtNum(c.amount) + ' ' + (c.type === 'money' ? '金币' : '点券');
  }
  function cooldownFor(p) {
    if (!state || !state.cooldownRemaining) return 0;
    const cur = state.activePool || (view && view.defaultPool);
    return (cur && p.name === cur) ? state.cooldownRemaining : 0;
  }

  /* ---------- 概率明细 ---------- */
  function probHtml(p) {
    const rs = p.rewards || [];
    const total = rs.reduce(function (a, r) { return a + (r.weight || 1); }, 0);
    let html = '<span class="prob-total">权重合计 ' + total + '</span>';
    rs.forEach(function (r) {
      const pct = total ? ((r.weight || 1) / total * 100).toFixed(1) : '0.0';
      html += '<span class="prob-item">' + esc(decolor(r.display) || r.id) + '<b>' + pct + '%</b></span>';
    });
    return html;
  }

  /* ---------- 池卡 ---------- */
  // 主按钮右端的金色罗盘（纯 SVG，离线可用）
  var COMPASS_SVG =
    '<span class="compass" aria-hidden="true"><svg viewBox="0 0 48 48">'
    + '<circle cx="24" cy="24" r="21" fill="#e8b84b" stroke="#7c5314" stroke-width="2.6"/>'
    + '<circle cx="24" cy="24" r="15.4" fill="#f6e8c4" stroke="#a9792a" stroke-width="1.6"/>'
    + '<g stroke="#8a6420" stroke-width="1.7" stroke-linecap="round">'
    + '<line x1="24" y1="10.4" x2="24" y2="13.2"/><line x1="24" y1="34.8" x2="24" y2="37.6"/>'
    + '<line x1="10.4" y1="24" x2="13.2" y2="24"/><line x1="34.8" y1="24" x2="37.6" y2="24"/></g>'
    + '<path d="M24 13.5 L27.4 24 L24 34.5 L20.6 24 Z" fill="#d9573f" stroke="#7c2c1c" stroke-width="1"/>'
    + '<path d="M24 13.5 L27.4 24 L24 24 Z" fill="#f08a6e"/>'
    + '<circle cx="24" cy="24" r="2.7" fill="#5a3a0c"/></svg></span>';

  function drawButtonsHtml() {
    return '<button class="draw-btn lg" type="button" data-times="1">打捞一次' + COMPASS_SVG + '</button>'
      + '<button class="draw-btn sm" type="button" data-times="10">十连打捞</button>';
  }
  function miniButtonsHtml() {
    return '<button class="draw-btn md" type="button" data-times="1">打捞</button>'
      + '<button class="draw-btn sm" type="button" data-times="10">十连</button>';
  }

  // 小卡主题色：优先按池名语义，否则按顺序循环（主卡固定青潮）
  function themeForPool(name, index) {
    var n = String(name || '').toLowerCase();
    if (n.indexOf('珊瑚') >= 0 || n.indexOf('coral') >= 0 || n.indexOf('pink') >= 0) return 'theme-pink';
    if (n.indexOf('深渊') >= 0 || n.indexOf('abyss') >= 0 || n.indexOf('deep') >= 0 || n.indexOf('dark') >= 0) return 'theme-blue';
    if (n.indexOf('vip') >= 0 || n.indexOf('史诗') >= 0 || n.indexOf('epic') >= 0) return 'theme-purple';
    if (n.indexOf('金') >= 0 || n.indexOf('gold') >= 0 || n.indexOf('legend') >= 0) return 'theme-gold';
    return ['theme-blue', 'theme-pink', 'theme-purple', 'theme-gold'][index % 4];
  }

  function buildPoolCard(p, variant, theme) {
    const isFeature = variant === 'feature';
    const isVip = String(p.name || '').toLowerCase().indexOf('vip') >= 0;
    const cost = costOf(p);
    const cd = cooldownFor(p);

    const sec = document.createElement('section');
    sec.className = 'pool-card ' + (isFeature ? 'is-feature' : 'is-mini')
      + (isVip ? ' is-vip' : '') + ' ' + (theme || 'theme-teal');
    sec.id = 'floor-' + p.name;

    // 牌头右端斜切过渡：span 负责渐变填充与斜切裁剪，内联 SVG 负责斜曲线亮边
    const tabCut =
      '<span class="pc-tab-cut" aria-hidden="true">'
      + '<svg viewBox="0 0 46 64" preserveAspectRatio="none">'
      + '<path d="M0 1.4 H24 Q32 1.4 36.5 9 L44.5 23.2" fill="none" stroke="currentColor"'
      + ' stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"'
      + ' vector-effect="non-scaling-stroke"/>'
      + '</svg></span>';
    // 主卡用定制青金宝箱；小卡沿用池材质像素图标（真实物品）
    const headIcon = isFeature
      ? '<img src="assets/hero-chest.png" alt="">'
      : MC.iconSvg(poolIcon(p.name));

    const head =
      '<div class="pc-head">'
      + '<span class="pc-tab"><span class="pc-tab-main">'
      + '<span class="pc-icon">' + headIcon + '</span>'
      + '<h2 class="pc-title">' + esc(p.name) + '宝箱</h2>'
      + '</span>' + tabCut + '</span>'
      + '<span class="pc-rule"></span>'
      + (cd > 0 ? '<span class="pc-cd">冷却 ' + Math.ceil(cd / 1000) + 's</span>' : '')
      + (cost
          ? '<span class="pc-cost">' + costLabel(cost) + '</span>'
          : '<span class="pc-free">免费</span>')
      + '</div>';

    const body = isFeature
      ? '<div class="pc-body"><div class="pc-slots slots-row"></div>'
        + '<div class="pc-side">' + drawButtonsHtml() + '</div></div>'
      : '<div class="pc-body"><div class="pc-slots slots-grid"></div></div>'
        + '<div class="pc-actions">' + miniButtonsHtml() + '</div>';

    const prob =
      '<details class="pc-prob"><summary>概率与权重详情</summary>'
      + '<div class="prob-grid">' + probHtml(p) + '</div></details>';

    sec.innerHTML = head + body + prob;

    const slots = sec.querySelector('.pc-slots');
    (p.rewards || []).forEach(function (r) {
      const rar = rarityOf(r, p);
      const slotEl = MC.renderSlot(slotItem(r, rar), { rarity: rar });
      applyOceanIcon(slotEl, r);
      slots.appendChild(slotEl);
    });

    sec.querySelectorAll('.draw-btn').forEach(function (btn) {
      btn.addEventListener('click', function () {
        doDraw(p.name, parseInt(btn.dataset.times, 10) || 1);
      });
    });
    return sec;
  }

  function pickFeatureName(pools) {
    const cur = state && state.activePool;
    if (cur && pools.some(function (p) { return p.name === cur; })) return cur;
    if (view && view.defaultPool && pools.some(function (p) { return p.name === view.defaultPool; })) {
      return view.defaultPool;
    }
    return pools[0].name;
  }

  function renderFloors() {
    const featureSlot = document.getElementById('featureSlot');
    const miniGrid = document.getElementById('miniGrid');
    const emptySlot = document.getElementById('emptySlot');
    const subRow = document.getElementById('subRow');
    featureSlot.innerHTML = '';
    miniGrid.innerHTML = '';
    emptySlot.innerHTML = '';

    const pools = (view && view.pools) || [];
    if (!pools.length) {
      subRow.style.display = 'none';
      emptySlot.innerHTML = '<div class="empty">当前没有可展示的奖池。</div>';
      return;
    }
    subRow.style.display = '';

    const featureName = pickFeatureName(pools);
    const feature = pools.filter(function (p) { return p.name === featureName; })[0] || pools[0];
    const rest = pools.filter(function (p) { return p !== feature; });

    featureSlot.appendChild(buildPoolCard(feature, 'feature', 'theme-teal'));
    rest.forEach(function (p, i) {
      miniGrid.appendChild(buildPoolCard(p, 'mini', themeForPool(p.name, i)));
    });

    buildElevator();
    observeFloors();
  }

  /* ---------- 电梯 ---------- */
  function elevItem(id, label) {
    const a = document.createElement('a');
    a.href = '#' + id; a.dataset.target = id;
    a.innerHTML = '<span class="elev-label">' + esc(label) + '</span><span class="elev-dot"></span>';
    a.addEventListener('click', function (e) {
      e.preventDefault();
      const el = document.getElementById(id);
      if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
    return a;
  }
  function buildElevator() {
    const nav = document.getElementById('elevator');
    nav.innerHTML = '';
    nav.appendChild(elevItem('hero', '首页'));
    ((view && view.pools) || []).forEach(function (p) {
      nav.appendChild(elevItem('floor-' + p.name, p.name));
    });
  }
  function observeFloors() {
    const links = document.querySelectorAll('.elevator a');
    const ids = ['hero'].concat(((view && view.pools) || []).map(function (p) { return 'floor-' + p.name; }));
    function setActive(id) {
      links.forEach(function (a) { a.classList.toggle('active', a.dataset.target === id); });
    }
    if ('IntersectionObserver' in window) {
      const obs = new IntersectionObserver(function (entries) {
        entries.forEach(function (en) { if (en.isIntersecting) setActive(en.target.id); });
      }, { rootMargin: '-45% 0px -45% 0px', threshold: 0 });
      ids.forEach(function (id) {
        const el = document.getElementById(id);
        if (el) obs.observe(el);
      });
    } else {
      window.addEventListener('scroll', function () {
        let cur = 'hero';
        ids.forEach(function (id) {
          const el = document.getElementById(id);
          if (el && el.getBoundingClientRect().top <= window.innerHeight * 0.5) cur = id;
        });
        setActive(cur);
      }, { passive: true });
    }
  }

  /* ---------- 抽奖 / 领取 ---------- */
  function mockDraw(pool, times) {
    if (!state || !state.name) { showToast('请先在游戏内登录', 'err'); return; }
    showToast('正在开启 ' + pool + ' 宝箱…', 'gold');
    const target = ((view && view.pools) || []).filter(function (p) { return p.name === pool; })[0]
      || (view && view.pools && view.pools[0]);
    const rs = (target && target.rewards) || [];
    const results = [];
    for (let i = 0; i < times; i++) {
      const r = rs[Math.floor(Math.random() * rs.length)];
      results.push({
        ok: true,
        reward: { id: r.id, type: r.type, material: r.material, display: r.display, name: r.name, amount: r.amount, weight: r.weight, command: r.command }
      });
    }
    playDraw(target || { name: pool, rewards: rs }, results);
    state.pendingCount = pendingCount() + times;
    renderClaim();
    renderPlayerBar();
  }

  function doDraw(pool, times) {
    if (MOCK) return mockDraw(pool, times);
    if (!state || !state.name) { showToast('请先在游戏内登录', 'err'); return; }
    showToast('正在开启 ' + pool + ' 宝箱…', 'gold');
    MC.api('/player/draw/' + encodeURIComponent(pool), { method: 'POST', body: { times: times } })
      .then(function (res) {
        const d = res.json || {};
        const results = d.results || [];
        let ok = 0; const fail = [];
        results.forEach(function (r) {
          if (r.ok) ok++; else fail.push(r.message || r.status);
        });
        // 修复：原代码此处误写为未定义的 p，真实抽奖成功后会抛 ReferenceError
        if (ok > 0) playDraw(pool, results);
        if (fail.length) showToast(fail.slice(0, 2).join('；'), 'err');
        refresh();
      })
      .catch(function () { showToast('网络错误，请稍后再试', 'err'); });
  }

  function claimAll() {
    MC.api('/player/claim', { method: 'POST', body: { target: 'all' } })
      .then(function (res) {
        const d = res.json || {};
        showToast(d.msg || ('已领取 ' + (d.claimed || 0) + ' 项'),
          (d.failed || d.expired) ? 'gold' : 'ok');
        refresh();
      })
      .catch(function () { showToast('网络错误，领取失败', 'err'); });
  }

  function refresh() {
    return MC.api('/player/state').then(function (res) {
      state = res.json || state;
      renderPlayerBar();
      renderEconomy();
      renderBadges();
      renderClaim();
    }).catch(function () { /* 状态刷新失败不打断抽奖动画 */ });
  }

  /* ---------- 抽奖动画：蓄力光环 + 流星 + 全屏辉光 + 粒子 + 卡片揭示 ---------- */
  function drawMaterial(rw) {
    return (rw && rw.material) || pseudoMaterial(rw || {});
  }
  /* 抽奖揭示图标：优先深海定制 SVG，否则回退原版材质图标。 */
  function rewardIconHtml(rw) {
    return oceanIconHtml(rw) || MC.resolveIcon(drawMaterial(rw));
  }

  var fxCanvas, fxCtx, fxRAF = 0, fxMeteors = [], fxParticles = [], fxRunning = false, fxResizeBound = false;
  function fxSetup() {
    fxCanvas = document.getElementById('drawCanvas');
    fxCtx = fxCanvas.getContext('2d');
    fxResize();
    if (!fxResizeBound) { window.addEventListener('resize', fxResize); fxResizeBound = true; }
  }
  function fxResize() {
    if (!fxCanvas) return;
    var dpr = window.devicePixelRatio || 1;
    fxCanvas.width = Math.max(1, fxCanvas.clientWidth * dpr);
    fxCanvas.height = Math.max(1, fxCanvas.clientHeight * dpr);
    fxCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }
  function fxStart() { if (fxRunning) return; fxRunning = true; fxRAF = requestAnimationFrame(fxFrame); }
  function fxStop() {
    fxRunning = false; if (fxRAF) cancelAnimationFrame(fxRAF); fxRAF = 0;
    fxMeteors = []; fxParticles = [];
    if (fxCtx) fxCtx.clearRect(0, 0, fxCanvas.clientWidth, fxCanvas.clientHeight);
  }
  function fxFrame() {
    var w = fxCanvas.clientWidth, h = fxCanvas.clientHeight;
    fxCtx.clearRect(0, 0, w, h);
    for (var i = fxMeteors.length - 1; i >= 0; i--) {
      var m = fxMeteors[i];
      m.t += 1 / (m.dur * 60);
      var e = m.t >= 1 ? 1 : (1 - Math.pow(1 - m.t, 3));
      var x = m.x0 + (m.x1 - m.x0) * e, y = m.y0 + (m.y1 - m.y0) * e;
      m.trail.push({ x: x, y: y }); if (m.trail.length > 16) m.trail.shift();
      for (var j = 0; j < m.trail.length; j++) {
        var p = m.trail[j], a = j / m.trail.length;
        fxCtx.globalAlpha = a * 0.55; fxCtx.fillStyle = m.color;
        fxCtx.beginPath(); fxCtx.arc(p.x, p.y, (1 - a) * 3 + 1.5, 0, Math.PI * 2); fxCtx.fill();
      }
      fxCtx.globalAlpha = 1;
      var g = fxCtx.createRadialGradient(x, y, 0, x, y, 18);
      g.addColorStop(0, '#ffffff'); g.addColorStop(0.35, m.color); g.addColorStop(1, 'transparent');
      fxCtx.fillStyle = g; fxCtx.beginPath(); fxCtx.arc(x, y, 18, 0, Math.PI * 2); fxCtx.fill();
      if (m.t >= 1) { if (!m.done) { m.done = true; if (m.onArrive) m.onArrive(x, y); } fxMeteors.splice(i, 1); }
    }
    for (var k = fxParticles.length - 1; k >= 0; k--) {
      var pt = fxParticles[k];
      pt.life -= 1; pt.x += pt.vx; pt.y += pt.vy; pt.vy += 0.05; pt.vx *= 0.98; pt.vy *= 0.98;
      var la = Math.max(0, pt.life / pt.maxLife);
      fxCtx.globalAlpha = la; fxCtx.fillStyle = pt.color;
      fxCtx.beginPath(); fxCtx.arc(pt.x, pt.y, pt.size * la + 0.6, 0, Math.PI * 2); fxCtx.fill();
      if (pt.life <= 0) fxParticles.splice(k, 1);
    }
    fxCtx.globalAlpha = 1;
    if (fxRunning) fxRAF = requestAnimationFrame(fxFrame);
  }
  function fxMeteor(x0, y0, x1, y1, color, dur, onArrive) {
    fxMeteors.push({ x0: x0, y0: y0, x1: x1, y1: y1, t: 0, dur: dur || 0.9, color: color, trail: [], onArrive: onArrive, done: false });
    fxStart();
  }
  function fxBurst(x, y, color, n) {
    n = n || 60;
    var palette = [color, color, '#ffffff', '#ffffff', MC.BAND.gold.color];
    for (var i = 0; i < n; i++) {
      var ang = Math.random() * Math.PI * 2, sp = 2 + Math.random() * 8;
      fxParticles.push({
        x: x, y: y, vx: Math.cos(ang) * sp, vy: Math.sin(ang) * sp - 2.2,
        life: 38 + Math.random() * 34, maxLife: 72,
        size: 1.4 + Math.random() * 2.6,
        color: palette[Math.floor(Math.random() * palette.length)]
      });
    }
    fxStart();
  }

  function playDraw(pool, results) {
    const ok = results.filter(function (r) { return r.ok && r.reward; });
    if (!ok.length) return;
    const items = ok.map(function (r) { return { rw: r.reward, rarity: rarityOf(r.reward, pool) }; });
    let featured = items[0];
    items.forEach(function (it) { if (_RARITY_RANK[it.rarity] > _RARITY_RANK[featured.rarity]) featured = it; });
    const band = MC.rarityBand(featured.rarity);
    const bandMeta = MC.BAND[band];

    const overlay = document.getElementById('drawOverlay');
    const box = document.getElementById('drawBox');
    const feature = document.getElementById('drawFeature');
    const grid = document.getElementById('drawGrid');
    const hint = document.getElementById('drawHint');
    const dismiss = document.getElementById('drawDismiss');
    const charge = document.getElementById('drawCharge');
    const bloom = document.getElementById('drawBloom');

    overlay.hidden = false;
    overlay.style.setProperty('--band', bandMeta.color);
    overlay.style.setProperty('--bandglow', bandMeta.glow);
    fxSetup();

    box.className = 'draw-box'; feature.className = 'draw-feature'; feature.innerHTML = '';
    grid.innerHTML = ''; dismiss.className = 'draw-dismiss draw-btn lg'; hint.className = 'draw-hint';
    charge.className = 'draw-charge'; bloom.className = 'draw-bloom';
    fxStop();
    void box.offsetWidth;

    let revealed = false;
    function reveal() {
      if (revealed) return; revealed = true;
      charge.classList.remove('show');
      box.classList.add('done');
      bloom.classList.add('show');
      setTimeout(function () { bloom.classList.remove('show'); }, 950);

      const meta = MC.rarityMeta[featured.rarity] || MC.rarityMeta.common;
      feature.style.setProperty('--rcol', meta.color);
      feature.style.setProperty('--rcolglow', meta.glow);
      feature.innerHTML =
        '<div class="fi-tag">' + (items.length > 1 ? '✦ 最佳收获' : '获得奖励') + '</div>' +
        '<div class="fi-icon">' + rewardIconHtml(featured.rw) + '</div>' +
        '<div class="fi-name">' + esc(decolor(featured.rw.display) || decolor(featured.rw.name) || labelType((featured.rw.type || 'ITEM').toUpperCase())) + '</div>' +
        '<div class="fi-rar">' + RARITY_LABEL[featured.rarity] + '</div>';
      feature.classList.add('show');

      const rest = items.filter(function (it) { return it !== featured; });
      rest.forEach(function (it, i) {
        const card = document.createElement('div');
        card.className = 'draw-card r-' + it.rarity;
        card.style.animationDelay = (0.1 * i) + 's';
        card.innerHTML =
          '<div class="dc-icon">' + rewardIconHtml(it.rw) + '</div>' +
          '<div class="dc-name">' + MC.colorToHtml(it.rw.display || it.rw.name || labelType((it.rw.type || 'ITEM').toUpperCase())) + '</div>';
        grid.appendChild(card);
        void card.offsetWidth;
        card.classList.add('in');
      });
      dismiss.classList.add('show');
      hint.classList.add('show');
    }

    charge.classList.add('show');
    box.classList.add('shake');
    setTimeout(function () { box.classList.add('open'); }, 420);

    const rect = box.getBoundingClientRect();
    const vw = window.innerWidth, vh = window.innerHeight;
    const sx = rect.left + rect.width / 2, sy = rect.top + rect.height / 2;
    const tx = vw / 2, ty = vh * 0.46;
    const count = Math.min(items.length, 10);
    let launched = 0, arrived = 0;
    function launch(delay, fromEdge) {
      setTimeout(function () {
        const x0 = fromEdge ? -40 : sx;
        const y0 = fromEdge ? vh * (0.12 + Math.random() * 0.42) : sy;
        fxMeteor(x0, y0, tx, ty, bandMeta.color, 0.85, function (ex, ey) {
          arrived++;
          fxBurst(ex, ey, bandMeta.color, band === 'gold' ? 95 : band === 'purple' ? 66 : 46);
          if (arrived >= Math.min(launched, count)) reveal();
        });
        launched++;
      }, delay);
    }
    if (items.length > 1) {
      for (let i = 0; i < count; i++) launch(700 + i * 110, true);
    } else {
      launch(700, false);
    }

    function close() {
      overlay.hidden = true;
      box.classList.remove('open', 'done');
      charge.className = 'draw-charge'; bloom.className = 'draw-bloom';
      fxStop();
    }
    dismiss.onclick = close;
    overlay.onclick = function (e) { if (e.target === overlay) close(); };
  }

  /* ---------- Mock（?mock=1 预览，三池对应设计稿 1 大 + 2 小） ---------- */
  var MOCK_VIEW = {
    defaultPool: 'tide',
    costEnabled: true,
    cost: { type: 'points', amount: 100 },
    pools: [
      {
        name: '潮汐', costEnabled: true, cost: { type: 'points', amount: 100 },
        rewards: [
          { id: 'emerald', type: 'ITEM', material: 'EMERALD', amount: 16, weight: 30, display: '&a海蓝珊瑚 x16' },
          { id: 'pearl', type: 'ITEM', material: 'ENDER_PEARL', amount: 1, weight: 24, display: '&f深海珍珠' },
          { id: 'apple', type: 'ITEM', material: 'GOLDEN_APPLE', amount: 1, weight: 16, display: '&6黄金贝壳' },
          { id: 'star', type: 'ITEM', material: 'NETHER_STAR', amount: 1, weight: 10, display: '&e海星' },
          { id: 'coin', type: 'MONEY', amount: 1000, weight: 14, display: '&e1000 金币' },
          { id: 'sword', type: 'ITEM', material: 'DIAMOND_SWORD', amount: 1, weight: 6, display: '&b海神三叉戟' }
        ]
      },
      {
        name: '珊瑚', costEnabled: true, cost: { type: 'points', amount: 60 },
        rewards: [
          { id: 'redstone', type: 'ITEM', material: 'REDSTONE', amount: 8, weight: 34, display: '&c粉珊瑚 x8' },
          { id: 'pearl2', type: 'ITEM', material: 'ENDER_PEARL', amount: 1, weight: 26, display: '&f珍珠' },
          { id: 'coin2', type: 'MONEY', amount: 500, weight: 24, display: '&e500 金币' },
          { id: 'bottle', type: 'POINTS', amount: 30, weight: 16, display: '&b30 点券' }
        ]
      },
      {
        name: '深渊', costEnabled: true, cost: { type: 'points', amount: 200 },
        rewards: [
          { id: 'diamond', type: 'ITEM', material: 'DIAMOND', amount: 4, weight: 34, display: '&b深渊珊瑚 x4' },
          { id: 'star2', type: 'ITEM', material: 'NETHER_STAR', amount: 1, weight: 22, display: '&6深海海星' },
          { id: 'block', type: 'ITEM', material: 'DIAMOND_BLOCK', amount: 2, weight: 24, display: '&b深海珍珠 x2' },
          { id: 'totem', type: 'ITEM', material: 'TOTEM', amount: 1, weight: 20, display: '&d海神三叉戟' }
        ]
      }
    ]
  };
  // 结构与后端 PlayerStateVO 完全一致（money/points + LimitVO.total），
  // 仅用于 ?mock=1 离线预览；真实环境全部来自 /player/state。
  var MOCK_STATE = {
    name: 'PreviewPlayer', activePool: '潮汐', totalDraws: 128,
    pendingCount: 2, cooldownRemaining: 0,
    money: 1280, points: 240,
    daily: { enabled: true, remaining: 2, total: 5 },
    weekly: { enabled: true, remaining: 1, total: 10 },
    pity: { enabled: true, remaining: 0, total: 50 }
  };

  /* ---------- 启动 ---------- */
  function renderAll() {
    renderEconomy();
    renderBadges();
    renderPlayerBar();
    renderClaim();
    renderFloors();
  }

  /* 全局按钮点击涟漪（事件委托，覆盖动态重建的卡片按钮与抽奖弹层按钮） */
  function bindRipple() {
    document.addEventListener('pointerdown', function (e) {
      var t = e.target;
      var b = t && t.closest ? t.closest('.draw-btn') : null;
      if (!b || b.disabled) return;
      var rect = b.getBoundingClientRect();
      var d = Math.max(rect.width, rect.height);
      var s = document.createElement('span');
      s.className = 'ripple';
      s.style.width = d + 'px';
      s.style.height = d + 'px';
      s.style.left = (e.clientX - rect.left - d / 2) + 'px';
      s.style.top = (e.clientY - rect.top - d / 2) + 'px';
      b.appendChild(s);
      setTimeout(function () { if (s.parentNode) s.parentNode.removeChild(s); }, 650);
    });
  }

  function boot() {
    initBubbles();
    bindClaim();
    bindRipple();

    if (location.search.indexOf('mock=1') >= 0) {
      MOCK = true;
      view = MOCK_VIEW;
      state = MOCK_STATE;
      renderAll();
      return;
    }

    MC.api('/view/pools').then(function (res) {
      view = res.json || {};
      return MC.api('/player/state').catch(function () { return { json: null }; });
    }).then(function (res) {
      state = (res && res.json) || null;
      renderAll();
    }).catch(function () {
      const subRow = document.getElementById('subRow');
      if (subRow) subRow.style.display = 'none';
      const emptySlot = document.getElementById('emptySlot');
      if (emptySlot) {
        emptySlot.innerHTML =
          '<div class="empty">无法加载礼包数据，请确认在游戏服务器环境中访问（或加 ?mock=1 预览）。</div>';
      }
    });
  }
  boot();
})();
