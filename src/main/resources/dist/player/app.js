/* =====================================================================
 * SOYSOceanBox 网页共享脚本
 *  - 物品图标库：精选手绘像素图标（ICONS）+ 材质族程序化生成（resolveIcon）
 *  - MC 背包槽位渲染（含稀有度描边）+ tooltip
 *  - fetch 封装 / 颜色码转换
 *  由 index.html（用户侧 Hypixel 页）引用；ERP 后台为独立 Vue 构建，不依赖本文件。
 *  API 前缀优先取框架注入的 __SOYS_CONTEXT__.apiFullPrefix，其次按当前页面路径
 *  /web/plugins/<插件名> 推导，最后才回退同名默认值（改 api-prefix / 换网关时无需改代码）。
 * ===================================================================== */
(function () {
  'use strict';

  var PLUGIN_NAME = 'SOYSOceanBox';

  var API_BASE = (function () {
    try {
      var ctx = window.SOYS_CONTEXT;
      if (ctx && ctx.apiFullPrefix) {
        return String(ctx.apiFullPrefix).replace(/\/+$/, '');
      }
    } catch (e) { /* 上下文未注入时忽略 */ }
    var m = /\/web\/plugins\/([^\/]+)/i.exec(location.pathname || '');
    if (m && m[1]) {
      return '/api/plugins/' + m[1];
    }
    return '/api/plugins/' + PLUGIN_NAME;
  })();

  /* ---------------- 像素图标 ---------------- */

  /* 颜色字符 -> 色值（精选层使用） */
  var PAL = {
    K:'#2b2b2b', W:'#ffffff', L:'#cfd6e6', S:'#d7dce6', S2:'#8b93a3',
    D:'#6ff0df', D2:'#23a99a', E:'#55e07a', E2:'#1f9e44',
    G:'#ffd866', G2:'#e3a521', N:'#f6f2dc', N2:'#c9b879',
    P:'#c06fe6', R:'#e8503f', B:'#5a86e6', O:'#ff8f3d', T:'#8a5a32',
    C:'#3ec6da', Y:'#ffe14a', M:'#ff94d8', Q:'#101018', U:'#6a4a28'
  };

  /* 通用：锭（ingot）形状，主色 m / 暗色 h（m,h 为 PAL 颜色字符） */
  function ingot(m, h) {
    return [
      '................',
      '................',
      '.....KKKKKK.....',
      '....K' + m + m + m + m + 'K....',
      '...K' + m + m + m + m + m + 'K...',
      '..K' + m + m + m + m + m + m + h + 'K..',
      '..K' + m + m + m + m + m + h + h + 'K..',
      '.K' + m + m + m + m + m + h + h + 'KK.',
      '.K' + m + m + m + m + h + h + h + 'KK.',
      '.KK' + m + m + h + h + h + h + 'KK..',
      '..KKKKKKKKKKK...',
      '................'
    ];
  }

  /* 宝石（钻石/绿宝石）形状（a 高光 / b 主体 / c 暗部） */
  function gem(a, b, c) {
    return [
      '................',
      '......KKKK......',
      '.....K' + a + a + 'K.....',
      '....K' + a + a + a + b + 'K....',
      '...K' + a + a + a + b + c + 'K...',
      '..K' + a + a + a + b + c + c + 'K..',
      '.K' + a + a + a + b + c + c + c + 'K.',
      'K' + a + a + a + b + c + c + c + c + 'K',
      '.K' + a + b + c + c + c + c + c + 'K.',
      '..K' + b + c + c + c + c + 'K..',
      '...K' + c + c + c + 'K...',
      '....K' + c + c + 'K....',
      '.....K' + c + 'K.....',
      '......KK.......',
      '................'
    ];
  }

  var ICONS = {
    DIAMOND: gem('W', 'D', 'D2'),
    EMERALD: gem('W', 'E', 'E2'),
    IRON_INGOT: ingot('S', 'S2'),
    GOLD_INGOT: ingot('G', 'G2'),

    NETHER_STAR: [
      '................',
      '.......Y........',
      '......YGY.......',
      '..Y...YGY...Y...',
      '...Y.YGGGGY.Y...',
      '....Y' + 'G' + 'N' + 'N' + 'G' + 'Y....',
      'Y' + 'Y' + 'GG' + 'N' + 'N' + 'N' + 'GG' + 'Y' + 'Y',
      '.Y' + 'G' + 'N' + 'N' + 'W' + 'N' + 'N' + 'G' + 'Y.',
      '..Y' + 'G' + 'N' + 'W' + 'W' + 'N' + 'G' + 'Y..',
      '...Y' + 'G' + 'N' + 'N' + 'N' + 'G' + 'Y...',
      '....Y' + 'G' + 'N' + 'N' + 'G' + 'Y....',
      '...Y.YGGGGY.Y...',
      '..Y...YGY...Y...',
      '......YGY.......',
      '.......Y........',
      '................'
    ],

    TOTEM: [
      '................',
      '....KKKKKK......',
      '...K' + 'T' + 'T' + 'T' + 'T' + 'K.....',
      '...K' + 'T' + 'K' + 'T' + 'K' + 'T' + 'K.....',
      '...K' + 'T' + 'T' + 'T' + 'T' + 'K.....',
      '....K' + 'T' + 'T' + 'T' + 'K......',
      '...K' + 'O' + 'O' + 'O' + 'O' + 'K.....',
      '..K' + 'O' + 'O' + 'G' + 'O' + 'O' + 'K....',
      '..K' + 'O' + 'O' + 'O' + 'O' + 'O' + 'K....',
      '..K' + 'T' + 'T' + 'T' + 'T' + 'T' + 'K....',
      '..K' + 'T' + 'O' + 'T' + 'O' + 'T' + 'K....',
      '..K' + 'T' + 'T' + 'T' + 'T' + 'T' + 'K....',
      '..K' + 'T' + 'T' + 'T' + 'T' + 'T' + 'K....',
      '...KK' + 'T' + 'T' + 'T' + 'KK....',
      '....KKKKKK......',
      '................'
    ],

    DIAMOND_SWORD: [
      '..............D2',
      '.............DD2',
      '............DD.2',
      '...........DD...',
      '..........DD....',
      '.........DD.....',
      '........DD......',
      '.......DD.......',
      '......DD........',
      '.....DD.........',
      '....DD..........',
      '...DD...........',
      '..G2............',
      '.T.G2...........',
      '....T...........',
      '................'
    ],

    ENDER_PEARL: [
      '................',
      '.....KKKKK......',
      '....KDDDDDK.....',
      '...KDDDKDDDK....',
      '..KDDDKKKDDDK...',
      '..KDDKKKKKDDK...',
      '.KDDKKKKKKDDDK..',
      '.KDKKKKKKKKDDK..',
      '.KDDKKKKKKKDDK..',
      '..KDDKKKKKDDK...',
      '..KDDDKKKDDDK...',
      '...KDDDDDDDK....',
      '....KDDDDDK.....',
      '.....KKKKK......',
      '................',
      '................'
    ],

    GOLDEN_APPLE: [
      '................',
      '.....KKKK.......',
      '....KGGGGK......',
      '...KGGGGGGK..R..',
      '..KGGKGGGGGK.R..',
      '..KGGGGGGGGKR...',
      '.KGGGGGGGGGK....',
      '.KGGGGGGGGGK....',
      '.KGGGGGGGGGK....',
      '..KGGGGGGGK.....',
      '..KGGGGGGK......',
      '...KGGGGK.......',
      '....KGGK........',
      '.....KK.........',
      '................',
      '................'
    ],

    EXPERIENCE_BOTTLE: [
      '................',
      '......KKK.......',
      '......K' + 'G' + 'K.......',
      '.....KGGK.......',
      '.....KGGK.......',
      '....KGGGGK......',
      '...KGGGGGGK.....',
      '...KG' + 'Y' + 'GG' + 'Y' + 'GK....',
      '...KGG' + 'Y' + 'Y' + 'GGK....',
      '...KGGGGGGK.....',
      '...KGG' + 'Y' + 'GGGK.....',
      '....KGGGGK......',
      '.....KGGK.......',
      '.....KKKK.......',
      '................',
      '................'
    ],

    CHEST: [
      '................',
      '.KKKKKKKKKKKKKK.',
      '.KUUUUUUUUUUUUK.',
      '.KUUUUUUGUUUUUK.',
      '.KKKKKKKKKKKKKK.',
      '.KGGGGGGGGGGGGK.',
      '.KGGGGGGGGGGGGK.',
      '.KGGGGGGGGGGGGK.',
      '.KGGGGGGKGGGGGK.',
      '.KGGGGGKGGGGGGK.',
      '.KGGGGGGGGGGGGK.',
      '.KKKKKKKKKKKKKK.',
      '................',
      '................',
      '................',
      '................'
    ],

    BOOK: [
      '................',
      '..KKKKKK........',
      '..KRRRRKKKK.....',
      '..KRWRRRRRK.....',
      '..KRWRRRRRK.....',
      '..KRWRRRRRK.....',
      '..KRWRRRRRK.....',
      '..KRWRRRRRK.....',
      '..KRWRRRRRK.....',
      '..KRWRRRRRK.....',
      '..KRWRRRRRK.....',
      '..KRRRRRRRK.....',
      '..KKKKKKKK......',
      '................',
      '................',
      '................'
    ],

    REDSTONE: dot('R', 'K'),
    OBSIDIAN: [
      'KKKKKKKKKKKKKKKK',
      'KQKQKQKKQKQKQKKQ',
      'KKPPKKQKKPPKKQKK',
      'KQKKQKQKQKKQKQKK',
      'KKQKKPPKKQKKPPKK',
      'KQKQKKQKQKQKKQKK',
      'KKPPKKQKKQKKQKPK',
      'KQKKQKQKKPPKKQKK',
      'KKQKKPPKKQKKQKQK',
      'KQKQKKQKQKKPPKKQ',
      'KKPPKKQKKQKKQKPK',
      'KQKKQKQKKQKKQKQK',
      'KKQKKPPKKQKKPPKK',
      'KQKQKKQKQKQKKQKK',
      'KKPPKKQKKQKKQKPK',
      'KKKKKKKKKKKKKKKK'
    ],
    BEDROCK: [
      'KKKKKKKKKKKKKKKK',
      'KQKKQKKKKQKKQKKQ',
      'KKKQKKKKKKQKKKKK',
      'KQKKKKQKKKKKQKKQ',
      'KKKKQKKKKQKKKKKK',
      'KKQKKKKKKKKQKKKK',
      'KQKKKKQKKKKKKQKK',
      'KKKKQKKKKKQKKKKQ',
      'KKQKKKKKKQKKKKKK',
      'KQKKKKQKKKKKKQKK',
      'KKKKQKKKKKKQKKKK',
      'KKQKKKKKKQKKKKKQ',
      'KQKKKKQKKKKQKKKK',
      'KKKKQKKKKKKKKQKK',
      'KKQKKKKKKQKKKKKK',
      'KKKKKKKKKKKKKKKK'
    ]
  };

  // 由 index.js 补充的方块图标（8x8 图案放大为 16x16）
  function blockIcon(pat) {
    var m = [];
    pat.forEach(function (r) {
      var row = r.split('').flatMap(function (ch) { return [ch, ch]; }).join('');
      m.push(row, row);
    });
    return m;
  }
  Object.assign(ICONS, {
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

  function dot(c, k) {
    return [
      '................',
      '.....' + k + k + k + k + '.....',
      '....' + k + c + c + c + k + '....',
      '...' + k + c + c + c + c + c + k + '...',
      '..' + k + c + c + c + c + c + c + k + '..',
      '..' + k + c + c + c + c + c + c + k + '..',
      '..' + k + c + c + c + c + c + c + k + '..',
      '...' + k + c + c + c + c + c + k + '...',
      '....' + k + c + c + c + k + '....',
      '.....' + k + k + k + k + '.....',
      '................',
      '................'
    ];
  }

  /* 把字符矩阵转为 16x16 SVG（CSS 控制尺寸） */
  function iconSvg(matrix) {
    var rects = [];
    for (var y = 0; y < matrix.length; y++) {
      var row = matrix[y];
      for (var x = 0; x < row.length; x++) {
        var ch = row.charAt(x);
        if (ch === '.') continue;
        var fill = PAL[ch] || '#888';
        rects.push('<rect x="' + x + '" y="' + y + '" width="1" height="1" fill="' + fill + '"/>');
      }
    }
    return '<svg viewBox="0 0 16 16" shape-rendering="crispEdges" xmlns="http://www.w3.org/2000/svg">'
      + rects.join('') + '</svg>';
  }

  /* ---------------- 材质族 → 颜色 / 形状（程序化兜底） ---------------- */

  // 已知材质族的基础色（命中即用于生成图标；未命中走哈希兜底色）
  var FAMILY_COLOR = {
    DIAMOND: '#5fe4f3', EMERALD: '#6fd07f', GOLD: '#f5b942', IRON: '#cfd6e6',
    NETHERITE: '#7a5fb0', COAL: '#4a4a4a', REDSTONE: '#e8503f', LAPIS: '#5a86e6',
    QUARTZ: '#e8eaed', COPPER: '#c87b4a', AMETHYST: '#b07be0', PRISMARINE: '#3ec6da',
    GLOW: '#9cff7a', OBSIDIAN: '#2b2440', BEDROCK: '#3a3a3a', ICE: '#bfe8ff',
    SNOW: '#eaf4ff', SAND: '#e6d39a', CLAY: '#b07a5a', STONE: '#9aa3b2',
    WOOD: '#8a5a32', LEATHER: '#a9743b', BONE: '#e6e0cf', SLIME: '#7fd06f',
    NETHER: '#b04a3a', END: '#d8b6ff'
  };

  // 稀有度元数据（描边色 + 微光）
  var RARITY = {
    common:    { color: '#9aa3b2', glow: 'rgba(154,163,178,.25)' },
    uncommon:  { color: '#6fd07f', glow: 'rgba(111,208,127,.30)' },
    rare:      { color: '#5a86e6', glow: 'rgba(90,134,230,.35)' },
    epic:      { color: '#c06fe6', glow: 'rgba(192,111,230,.40)' },
    legendary: { color: '#f5b942', glow: 'rgba(245,185,66,.45)' }
  };

  /* 原神风三色光效档位：普通+优良=蓝 / 稀有+史诗=紫 / 传说=金（用于抽奖光效着色） */
  var BAND = {
    blue:   { color: '#5aa0ff', glow: 'rgba(90,160,255,.45)' },
    purple: { color: '#c06fe6', glow: 'rgba(192,111,230,.50)' },
    gold:   { color: '#ffd75e', glow: 'rgba(255,215,94,.55)' }
  };
  function rarityBand(rarity) {
    if (rarity === 'legendary') return 'gold';
    if (rarity === 'rare' || rarity === 'epic') return 'purple';
    return 'blue';
  }

  function _hex(c) { return c.replace('#', ''); }
  function _toRgb(c) {
    if (c.indexOf('hsl') === 0) {
      var m = /hsl\((\d+),\s*(\d+)%,\s*(\d+)%\)/.exec(c);
      if (m) return [parseInt(m[1], 10), 0, parseInt(m[3], 10)];
    }
    var h = _hex(c); if (h.length === 3) h = h[0] + h[0] + h[1] + h[1] + h[2] + h[2];
    var n = parseInt(h, 16); return [n >> 16 & 255, n >> 8 & 255, n & 255];
  }
  // dl ∈ [-1,1]，正=变亮，负=变暗
  function shade(hex, dl) {
    if (hex.indexOf('hsl') === 0) {
      var m = /hsl\((\d+),\s*(\d+)%,\s*(\d+)%\)/.exec(hex);
      if (m) { var l = Math.max(0, Math.min(100, parseInt(m[3], 10) + dl * 100)); return 'hsl(' + m[1] + ',' + m[2] + '%,' + l + '%)'; }
    }
    var c = _toRgb(hex);
    function f(x) { return Math.max(0, Math.min(255, Math.round(x + dl * 255))); }
    return 'rgb(' + f(c[0]) + ',' + f(c[1]) + ',' + f(c[2]) + ')';
  }

  // 由材质名推断族（决定生成哪种形状）
  function familyOf(mat) {
    if (/(SWORD|AXE|PICKAXE|SHOVEL|HOE)$/.test(mat) || mat === 'TRIDENT' || mat === 'SHEARS') return 'tool';
    if (/(HELMET|CHESTPLATE|LEGGINGS|BOOTS)/.test(mat)) return 'armor';
    if (/_INGOT|_NUGGET|_GEM$/.test(mat)) return 'ingot';
    if (/_BLOCK(S)?$/.test(mat) || mat === 'SLIME_BLOCK') return 'block';
    if (mat.indexOf('SPAWN_EGG') >= 0) return 'egg';
    if (/POTION|BOTTLE|EXPERIENCE_BOTTLE|_STEW|_SOUP/.test(mat)) return 'bottle';
    if (/(APPLE|BREAD|COOKIE|MELON|CARROT|POTATO|BEETROOT|FISH|CHICKEN|BEEF|PORK|RABBIT|MUTTON|STEAK|COOKED|RAW|CAKE|SWEET|BERRY|HONEY|PUFFERFISH|COD|SALMON|MUSHROOM)/.test(mat)) return 'food';
    if (mat === 'BOW' || mat === 'CROSSBOW') return 'bow';
    if (mat.indexOf('SHIELD') >= 0) return 'shield';
    if (mat.indexOf('BOOK') >= 0) return 'book';
    if (mat.indexOf('TOTEM') >= 0) return 'totem';
    if (mat.indexOf('CHEST') >= 0 || mat.indexOf('SHULKER') >= 0) return 'chest';
    if (/(DIAMOND|EMERALD|QUARTZ|LAPIS|REDSTONE|AMETHYST|NETHERITE|COAL|GOLD|IRON|COPPER|PRISMARINE|GLOW|OBSIDIAN)/.test(mat)) return 'gem';
    return 'tile';
  }

  // 由材质名推断基础色（命中 FAMILY_COLOR 或按字符串哈希得到稳定色相）
  function colorOf(mat) {
    for (var key in FAMILY_COLOR) { if (mat.indexOf(key) >= 0) return FAMILY_COLOR[key]; }
    var h = 0; for (var i = 0; i < mat.length; i++) { h = (h * 31 + mat.charCodeAt(i)) >>> 0; }
    return 'hsl(' + (h % 360) + ',52%,62%)';
  }

  // 由材质名取 1~2 字缩写作为兜底图标文字
  function monogram(material) {
    var name = prettyMaterial(material);
    var parts = name.split(' ');
    if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
    return name.substring(0, 2).toUpperCase();
  }

  var _gradSeq = 0;
  function svg16(inner) {
    return '<svg viewBox="0 0 16 16" shape-rendering="crispEdges" xmlns="http://www.w3.org/2000/svg">' + inner + '</svg>';
  }

  function genIngot(col) { PAL['X'] = col; PAL['x'] = shade(col, -0.3); return iconSvg(ingot('X', 'x')); }
  function genGem(col) { PAL['Y'] = shade(col, 0.3); PAL['Z'] = col; PAL['y'] = shade(col, -0.3); return iconSvg(gem('Y', 'Z', 'y')); }
  function genBlock(col) {
    PAL['X'] = col; PAL['x'] = shade(col, -0.18);
    var m = [];
    for (var y = 0; y < 16; y++) { var row = ''; for (var x = 0; x < 16; x++) { row += ((Math.floor(x / 4) + Math.floor(y / 4)) % 2 === 0) ? 'X' : 'x'; } m.push(row); }
    return iconSvg(m);
  }
  function genBottle(col) {
    var l = shade(col, 0.2), d = shade(col, -0.25);
    return svg16(
      '<rect x="6.5" y="1.5" width="3" height="3" fill="#cfd6e6"/>' +
      '<rect x="5" y="4.5" width="6" height="2" fill="#cfd6e6"/>' +
      '<rect x="4.5" y="6" width="7" height="9" rx="2" fill="rgba(220,228,236,.22)" stroke="#cfd6e6" stroke-width="0.8"/>' +
      '<rect x="5.5" y="9" width="5" height="5.5" rx="1" fill="' + col + '"/>' +
      '<rect x="6" y="9.5" width="1.1" height="4.5" fill="' + l + '" opacity=".6"/>'
    );
  }
  function genEgg(col) {
    var d = shade(col, -0.25);
    return svg16(
      '<ellipse cx="8" cy="9" rx="4.5" ry="6" fill="' + col + '"/>' +
      '<ellipse cx="8" cy="9" rx="4.5" ry="6" fill="none" stroke="' + d + '" stroke-width="0.8"/>' +
      '<circle cx="6.5" cy="7" r="1" fill="' + d + '"/>' +
      '<circle cx="9.6" cy="10.5" r="0.9" fill="' + d + '"/>' +
      '<circle cx="7.4" cy="11.6" r="0.7" fill="' + d + '"/>'
    );
  }
  function genTile(col, label) {
    var id = 'g' + (_gradSeq++);
    var d = shade(col, -0.3), l = shade(col, 0.18);
    var t = label
      ? '<text x="8" y="11" font-family="Segoe UI, Arial, sans-serif" font-size="7" font-weight="700" fill="#fff" text-anchor="middle" style="paint-order:stroke;stroke:rgba(0,0,0,.35);stroke-width:1.1">' + label + '</text>'
      : '';
    return svg16(
      '<defs><linearGradient id="' + id + '" x1="0" y1="0" x2="0" y2="1">' +
      '<stop offset="0" stop-color="' + l + '"/><stop offset="1" stop-color="' + d + '"/></linearGradient></defs>' +
      '<rect x="1.5" y="1.5" width="13" height="13" rx="3" fill="url(#' + id + ')"/>' +
      '<rect x="1.5" y="1.5" width="13" height="13" rx="3" fill="none" stroke="' + shade(col, -0.42) + '" stroke-width="0.8"/>' +
      t
    );
  }

  /* 任意材质 → SVG 图标（命中精选层优先，否则按族程序化生成，再否则哈希兜底 tile） */
  function resolveIcon(material) {
    var mat = (material || '').toUpperCase();
    if (ICONS[mat]) return iconSvg(ICONS[mat]);
    var fam = familyOf(mat), col = colorOf(mat);
    switch (fam) {
      case 'ingot': return genIngot(col);
      case 'block': return genBlock(col);
      case 'gem': return genGem(col);
      case 'bottle': return genBottle(col);
      case 'egg': return genEgg(col);
      default: return genTile(col, monogram(material));
    }
  }

  /* ---------------- 颜色 / 文本 ---------------- */

  var MC_COLORS = {
    '0':'#000000','1':'#0000aa','2':'#00aa00','3':'#00aaaa','4':'#aa0000','5':'#aa00aa',
    '6':'#ffaa00','7':'#aaaaaa','8':'#555555','9':'#5555ff','a':'#55ff55','b':'#55ffff',
    'c':'#ff5555','d':'#ff55ff','e':'#ffff55','f':'#ffffff'
  };
  function colorToHtml(text, base) {
    if (text == null) return '';
    var esc = String(text).replace(/&/g, '§');
    var parts = esc.split('§');
    var html = escapeHtml(parts[0]);
    var color = base || '#ffffff';
    for (var i = 1; i < parts.length; i++) {
      var code = parts[i].charAt(0);
      if (MC_COLORS[code]) { color = MC_COLORS[code]; }
      var rest = parts[i].slice(1);
      html += '<span style="color:' + color + '">' + escapeHtml(rest) + '</span>';
    }
    return html;
  }
  function escapeHtml(s) {
    return String(s).replace(/[&<>"]/g, function (c) {
      return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c];
    });
  }

  /* ---------------- 物品槽位渲染 ---------------- */

  var tooltipEl = null;

  function itemName(item) {
    if (item.name) return item.name;
    return prettyMaterial(item.material);
  }
  function prettyMaterial(m) {
    if (!m) return '未知物品';
    return m.toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, function (c) { return c.toUpperCase(); });
  }

  function renderSlot(item, opts) {
    opts = opts || {};
    var slot = document.createElement('div');
    slot.className = 'slot' + (opts.rarity ? ' r-' + opts.rarity : '');
    var px = document.createElement('div');
    px.className = 'px';
    px.innerHTML = resolveIcon(item.material);
    slot.appendChild(px);

    var amount = parseInt(item.amount, 10) || 1;
    if (amount > 1) {
      var amt = document.createElement('span');
      amt.className = 'amt';
      amt.textContent = amount;
      slot.appendChild(amt);
    }

    bindTooltip(slot, item);
    return slot;
  }

  function bindTooltip(el, item) {
    el.addEventListener('mouseenter', function () { showTooltip(item); });
    el.addEventListener('mousemove', moveTooltip);
    el.addEventListener('mouseleave', hideTooltip);
  }
  function showTooltip(item) {
    if (!tooltipEl) { tooltipEl = document.getElementById('tooltip'); }
    var nameColor = item.name ? '#ffffff' : '#55ff55';
    var html = '<div class="t-name" style="color:' + nameColor + '">' + colorToHtml(itemName(item)) + '</div>';
    if (item.lore && item.lore.length) {
      html += '<div class="t-lore">' + item.lore.map(colorToHtml).join('<br>') + '</div>';
    }
    var extra = [];
    if (item.enchants && item.enchants.length) {
      extra = extra.concat(item.enchants.map(function (e) {
        var p = e.split(':');
        return '<span style="color:#bbbbbb">' + prettyEnchant(p[0]) + ' ' + roman(p[1] || 1) + '</span>';
      }));
    }
    if (extra.length) html += '<div class="t-extra">' + extra.join('<br>') + '</div>';
    if (!item.name) html += '<div class="t-extra" style="color:#888">' + (item.material || '') + (item.data ? ':' + item.data : '') + '</div>';
    tooltipEl.innerHTML = html;
    tooltipEl.style.display = 'block';
  }
  function moveTooltip(e) {
    if (!tooltipEl) return;
    var x = e.clientX + 14, y = e.clientY + 12;
    var r = tooltipEl.getBoundingClientRect();
    if (x + r.width > window.innerWidth - 8) x = e.clientX - r.width - 14;
    if (y + r.height > window.innerHeight - 8) y = e.clientY - r.height - 12;
    tooltipEl.style.left = x + 'px';
    tooltipEl.style.top = y + 'px';
  }
  function hideTooltip() {
    if (tooltipEl) tooltipEl.style.display = 'none';
  }

  function prettyEnchant(name) {
    var map = {
      DAMAGE_ALL:'锋利', FIRE_ASPECT:'火焰附加', KNOCKBACK:'击退', PROTECTION_ENVIRONMENTAL:'保护',
      PROTECTION_FIRE:'火焰保护', PROTECTION_FALL:'摔落保护', ARROW_DAMAGE:'力量', ARROW_KNOCKBACK:'冲击',
      DURABILITY:'耐久', DIG_SPEED:'效率', LOOT_BONUS_BLOCKS:'时运', SILK_TOUCH:'精准采集',
      LOOT_BONUS_MOBS:'抢夺', DAMAGE_UNDEAD:'亡灵杀手', DAMAGE_ARTHROPODS:'节肢杀手', OXYGEN:'水下呼吸',
      WATER_WORKER:'水下速掘', THORNS:'荆棘', ARROW_FIRE:'火矢', ARROW_INFINITE:'无限'
    };
    return map[name] || name.toLowerCase().replace(/_/g, ' ');
  }
  function roman(n) {
    return ['','I','II','III','IV','V','VI','VII','VIII','IX','X'][n] || n;
  }

  /* ---------------- fetch ---------------- */

  function api(path, options) {
    options = options || {};
    options.credentials = 'same-origin';
    if (options.body && typeof options.body === 'object') {
      options.headers = options.headers || {};
      options.headers['Content-Type'] = 'application/json';
      options.body = JSON.stringify(options.body);
    }
    return fetch(API_BASE + path, options).then(function (resp) {
      return resp.json().then(function (json) {
        return { ok: resp.ok, status: resp.status, json: json };
      });
    });
  }

  /* ---------------- 导出 ---------------- */
  window.MC = {
    API_BASE: API_BASE,
    ICONS: ICONS,
    iconSvg: iconSvg,
    resolveIcon: resolveIcon,
    renderSlot: renderSlot,
    colorToHtml: colorToHtml,
    prettyMaterial: prettyMaterial,
    prettyEnchant: prettyEnchant,
    roman: roman,
    escapeHtml: escapeHtml,
    rarityMeta: RARITY,
    BAND: BAND,
    rarityBand: rarityBand,
    api: api
  };
})();
