/* ============================================================================
 * SOYSOceanBox 用户页（Hypixel 风格）：Hero + 奖池楼层 + 下滑电梯
 * 依赖 app.js 暴露的 window.MC（像素图标 / renderSlot / api）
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

  // 补充 app.js 未内置的方块图标（色符见 MC.PAL：D 钻石 / E 绿宝石 / G 金 / S 铁）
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

  /* ---------- 小工具 ---------- */
  function esc(s) { return MC.escapeHtml(String(s == null ? '' : s)); }
  function decolor(s) { return (s == null ? '' : String(s)).replace(/&[0-9a-fk-or]/gi, ''); }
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
    const n = name.toLowerCase();
    if (n.indexOf('vip') >= 0) return MC.ICONS.NETHER_STAR;
    if (n.indexOf('fest') >= 0 || n.indexOf('holiday') >= 0) return MC.ICONS.GOLDEN_APPLE;
    if (n.indexOf('emerald') >= 0) return MC.ICONS.EMERALD;
    if (n.indexOf('diamond') >= 0) return MC.ICONS.DIAMOND;
    return MC.ICONS.CHEST;
  }
  // 非 ITEM 奖项用一个可识别的伪材质，让 renderSlot 显示图标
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

  /* 由权重占比推导稀有度（与奖池内其他奖项比较，确定性、无需服务端额外字段） */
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
  function mkBtn(txt, cls, fn) {
    const b = document.createElement('button');
    b.className = cls; b.textContent = txt;
    b.addEventListener('click', fn);
    return b;
  }

  /* ---------- 自有 toast（多条堆叠） ---------- */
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

  /* ---------- Hero ---------- */
  document.getElementById('giftHero').innerHTML = MC.iconSvg(MC.ICONS.CHEST);

  function renderPlayerBar() {
    const bar = document.getElementById('playerBar');
    if (!state || !state.name) {
      bar.innerHTML = '<span class="pb-stat">未检测到游戏内身份，请在游戏内打开本页面。</span>';
      return;
    }
    const pend = state.pendingCount != null ? state.pendingCount
      : (state.pending ? state.pending.length : 0);
    bar.innerHTML =
      '<span class="pb-name">' + esc(state.name) + '</span>' +
      '<span class="pb-stat">当前宝箱：<b>' + esc(state.activePool || view.defaultPool || '-') + '</b></span>' +
      '<span class="pb-stat">累计抽奖：<b>' + (state.totalDraws || 0) + '</b></span>' +
      '<span class="pb-stat">待领取：<b>' + pend + '</b></span>';
    const claim = mkBtn('一键领取 (' + pend + ')', 'btn cyan sm', claimAll);
    if (!pend) claim.disabled = true;
    bar.appendChild(claim);
  }

  function costText() {
    if (!view.costEnabled) return '<span class="badge cyan">免费抽奖</span>';
    const c = view.cost || {};
    return '每次消耗 <b>' + (c.amount || 0) + '</b> ' + (c.type === 'money' ? '金币' : '点券');
  }
  function probText(p) {
    const rs = p.rewards || [];
    const total = rs.reduce(function (a, r) { return a + (r.weight || 1); }, 0);
    let html = '<span class="badge gold">权重合计 ' + total + '</span>';
    rs.forEach(function (r) {
      const pct = ((r.weight || 1) / total * 100).toFixed(1);
      html += '<span>' + esc(decolor(r.display) || r.id) + '：' + pct + '%</span>';
    });
    return html;
  }

  /* ---------- 楼层 ---------- */
  function renderFloors() {
    const main = document.getElementById('floors');
    main.innerHTML = '';
    (view.pools || []).forEach(function (p) {
      const isVip = p.name.toLowerCase().indexOf('vip') >= 0;
      const sec = document.createElement('section');
      sec.className = 'floor' + (isVip ? ' vip' : '');
      sec.id = 'floor-' + p.name;

      const head = document.createElement('div');
      head.className = 'floor-head';
      const icon = document.createElement('div');
      icon.className = 'floor-icon';
      icon.innerHTML = MC.iconSvg(poolIcon(p.name));
      const title = document.createElement('div');
      title.innerHTML = '<h2 class="floor-title">' + esc(p.name) + ' 宝箱</h2>'
        + '<div class="floor-meta">' + costText() + '</div>';
      const actions = document.createElement('div');
      actions.className = 'floor-actions';
      actions.appendChild(mkBtn('抽奖 x1', 'btn sm', function () { doDraw(p.name, 1); }));
      actions.appendChild(mkBtn('抽奖 x10', 'btn sm', function () { doDraw(p.name, 10); }));
      head.appendChild(icon); head.appendChild(title); head.appendChild(actions);
      sec.appendChild(head);

      const rw = document.createElement('div');
      rw.className = 'rewards';
      (p.rewards || []).forEach(function (r) {
        const rar = rarityOf(r, p);
        rw.appendChild(MC.renderSlot(slotItem(r, rar), { rarity: rar }));
      });
      sec.appendChild(rw);

      const foot = document.createElement('div');
      foot.className = 'floor-foot';
      foot.innerHTML = probText(p);
      sec.appendChild(foot);

      main.appendChild(sec);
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
    (view.pools || []).forEach(function (p) {
      nav.appendChild(elevItem('floor-' + p.name, p.name));
    });
  }
  function observeFloors() {
    const links = document.querySelectorAll('.elevator a');
    const ids = ['hero'].concat((view.pools || []).map(function (p) { return 'floor-' + p.name; }));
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

  /* mock 模式：本地合成抽奖结果，便于离线预览开箱/流星/揭示动画 */
  function mockDraw(pool, times) {
    if (!state || !state.name) { showToast('请先在游戏内登录', 'err'); return; }
    showToast('正在开启 ' + pool + ' 宝箱…', 'gold');
    const rs = pool.rewards || [];
    const results = [];
    for (let i = 0; i < times; i++) {
      const r = rs[Math.floor(Math.random() * rs.length)];
      results.push({
        ok: true,
        reward: { id: r.id, type: r.type, material: r.material, display: r.display, name: r.name, amount: r.amount, weight: r.weight, command: r.command }
      });
    }
    playDraw(pool, results);
    state.pendingCount = (state.pendingCount || 0) + times; renderPlayerBar();
  }

  /* ---------- 抽奖 / 领取 ---------- */
  function doDraw(pool, times) {
    if (MOCK) return mockDraw(pool, times);
    if (!state || !state.name) { showToast('请先在游戏内登录', 'err'); return; }
    showToast('正在开启 ' + pool + ' 宝箱…', 'gold');
    MC.api('/player/draw/' + pool, { method: 'POST', body: { times: times } })
      .then(function (res) {
        const d = res.json || {};
        const results = d.results || [];
        let ok = 0; const fail = [];
        results.forEach(function (r) {
          if (r.ok) ok++; else fail.push(r.message || r.status);
        });
        if (ok > 0) playDraw(p, results);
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
      });
  }
  function refresh() {
    return MC.api('/player/state').then(function (res) {
      state = res.json || {};
      renderPlayerBar();
    });
  }

  /* ---------- 抽奖动画：原神风 蓄力光环 + 流星 + 全屏辉光 + 爆发粒子 + 卡片揭示 ---------- */
  function drawMaterial(rw) {
    return (rw && rw.material) || pseudoMaterial(rw || {});
  }

  /* Canvas 光效引擎：流星拖尾 + 中心爆发粒子 */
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
    grid.innerHTML = ''; dismiss.className = 'draw-dismiss'; hint.className = 'draw-hint';
    charge.className = 'draw-charge'; bloom.className = 'draw-bloom';
    fxStop();
    void box.offsetWidth;

    let revealed = false;
    function reveal() {
      if (revealed) return; revealed = true;
      charge.classList.remove('show');
      bloom.classList.add('show');
      setTimeout(function () { bloom.classList.remove('show'); }, 950);

      const meta = MC.rarityMeta[featured.rarity] || MC.rarityMeta.common;
      feature.style.setProperty('--rcol', meta.color);
      feature.style.setProperty('--rcolglow', meta.glow);
      feature.innerHTML =
        '<div class="fi-tag">' + (items.length > 1 ? '✦ 最佳掉落' : '获得奖励') + '</div>' +
        '<div class="fi-icon">' + MC.resolveIcon(drawMaterial(featured.rw)) + '</div>' +
        '<div class="fi-name">' + esc(decolor(featured.rw.display) || decolor(featured.rw.name) || labelType((featured.rw.type || 'ITEM').toUpperCase())) + '</div>' +
        '<div class="fi-rar">' + RARITY_LABEL[featured.rarity] + '</div>';
      feature.classList.add('show');

      const rest = items.filter(function (it) { return it !== featured; });
      rest.forEach(function (it, i) {
        const card = document.createElement('div');
        card.className = 'draw-card r-' + it.rarity;
        card.style.animationDelay = (0.1 * i) + 's';
        card.innerHTML =
          '<div class="dc-icon">' + MC.resolveIcon(drawMaterial(it.rw)) + '</div>' +
          '<div class="dc-name">' + MC.colorToHtml(it.rw.display || it.rw.name || labelType((it.rw.type || 'ITEM').toUpperCase())) + '</div>';
        grid.appendChild(card);
        void card.offsetWidth;
        card.classList.add('in');
      });
      dismiss.classList.add('show');
      hint.classList.add('show');
    }

    // 阶段一：蓄力光环 + 宝箱开盖
    charge.classList.add('show');
    box.classList.add('shake');
    setTimeout(function () { box.classList.add('open'); }, 420);

    // 阶段二：流星（十连=流星雨自左侧依次划过；单抽=自宝箱升起）到达中心后爆发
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
      box.classList.remove('open');
      charge.className = 'draw-charge'; bloom.className = 'draw-bloom';
      fxStop();
    }
    dismiss.onclick = close;
    overlay.onclick = function (e) { if (e.target === overlay) close(); };
  }

  /* ---------- Mock（?mock=1 预览） ---------- */
  var MOCK_VIEW = {
    defaultPool: 'default', costEnabled: true,
    cost: { type: 'points', amount: 100 },
    pools: [
      { name: 'default', rewards: [
        { id: 'coins', type: 'MONEY', amount: 1000, weight: 40, display: '&e1000 金币' },
        { id: 'points', type: 'POINTS', amount: 50, weight: 28, display: '&b50 点券' },
        { id: 'diamond', type: 'ITEM', material: 'DIAMOND', amount: 1, weight: 18, display: '&b钻石 x1' },
        { id: 'emerald_cmd', type: 'COMMAND', command: 'give {player} emerald 1', weight: 9, display: '&a绿宝石 x1' },
        { id: 'totem', type: 'ITEM', material: 'TOTEM', amount: 1, weight: 4, display: '&d大地之角' },
        { id: 'heart', type: 'ITEM', material: 'NETHER_STAR', amount: 1, weight: 1, display: '&6海洋之心' }
      ]},
      { name: 'vip', rewards: [
        { id: 'vip_money', type: 'MONEY', amount: 5000, weight: 50, display: '&e5000 金币' },
        { id: 'vip_points', type: 'POINTS', amount: 300, weight: 30, display: '&b300 点券' },
        { id: 'vip_item', type: 'ITEM', material: 'DIAMOND_BLOCK', amount: 1, weight: 14, display: '&dVIP 钻石块' },
        { id: 'vip_star', type: 'ITEM', material: 'NETHER_STAR', amount: 1, weight: 5, display: '&6VIP 之星' },
        { id: 'vip_cmd', type: 'COMMAND', command: 'give {player} diamond 3', weight: 1, display: '&b钻石 x3' }
      ]}
    ]
  };
  var MOCK_STATE = {
    name: 'PreviewPlayer', activePool: 'default', totalDraws: 128,
    pendingCount: 2, cooldownRemaining: 0
  };

  /* ---------- 启动 ---------- */
  function boot() {
    if (location.search.indexOf('mock=1') >= 0) {
      MOCK = true;
      view = MOCK_VIEW; state = MOCK_STATE;
      renderFloors(); renderPlayerBar();
      return;
    }
    MC.api('/view/pools').then(function (res) {
      view = res.json || {};
      renderFloors();
      return MC.api('/player/state');
    }).then(function (res) {
      state = res.json || {};
      renderPlayerBar();
    }).catch(function () {
      document.getElementById('floors').innerHTML =
        '<div class="empty">无法加载礼包数据，请确认在游戏服务器环境中访问（或加 ?mock=1 预览）。</div>';
    });
  }
  boot();
})();
