(() => {
  'use strict';

  const SOMALI_CONSONANTS = ['B', 'T', 'J', 'X', 'KH', 'D', 'R', 'S', 'SH', 'DH', 'C', 'G', 'F', 'Q', 'K', 'L', 'M', 'N', 'W', 'H', 'Y'];
  const SOMALI_VOWELS = ['A', 'E', 'I', 'O', 'U'];
  const SOMALI_ALPHABET = [...SOMALI_CONSONANTS, ...SOMALI_VOWELS];
  const SOMALI_ORDER = new Map(SOMALI_ALPHABET.map((l, i) => [l.toLowerCase(), i]));
  const POS_OPTIONS = ['Dhammaan', 'Magac', 'Fal', 'Sifo', 'Falkaab', 'Erey-hawleed'];
  const PAGE_SIZE = 100;

  const SOMALI_SUFFIXES = [
    'nimada', 'nimadu', 'nimadii', 'nimadi',
    'yaasha', 'yaashu', 'yaashii',
    'yada', 'yadu', 'yadii', 'yadi',
    'aha', 'uhu', 'ihii', 'eed', 'ood', 'aad',
    'sha', 'shu', 'shii', 'shi',
    'kii', 'gii', 'hii', 'tii', 'dii',
    'ka', 'ga', 'ha', 'ta', 'da',
    'ku', 'gu', 'hu', 'tu', 'du',
    'ki', 'gi', 'hi', 'ti', 'di',
    'yaal', 'yo', 'o', 'a', 'u', 'i', 'e'
  ];

  const KB_ROW_1 = ['Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O'];
  const KB_ROW_2 = ['A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L'];
  const KB_ROW_3 = ['X', 'C', 'B', 'N', 'M'];

  const STORE_KEY = 'qaamuus_web_state_v1';

  const DEFAULT_STORE = {
    theme: 'dark',
    fontScale: 1,
    bookmarks: [],
    wordHistory: [],
    searchHistory: [],
    suggestions: [],
    quizStreak: 0,
    quizBest: 0,
    quizPlayed: 0,
    quizCorrect: 0,
    quizDailyDay: -1,
    quizDailyWon: false,
    ereyleStreak: 0,
    ereyleBest: 0,
    ereylePlayed: 0,
    ereyleWon: 0,
    ereyleDailyDay: -1,
    ereyleDailyGuesses: [],
    ereyleDailyFinished: false,
    ereyleDailyWon: false
  };

  function loadStore() {
    try {
      const parsed = JSON.parse(localStorage.getItem(STORE_KEY) || '{}');
      return { ...DEFAULT_STORE, ...parsed };
    } catch {
      return { ...DEFAULT_STORE };
    }
  }

  function saveStore() {
    try {
      localStorage.setItem(STORE_KEY, JSON.stringify(store));
    } catch {
      // Ignore quota errors
    }
  }

  let store = loadStore();
  let allWords = [];
  let wordById = new Map();
  let wordsByNorm = new Map();
  let wordsByFolded = new Map();
  let wotdCandidates = [];
  let fiveLetterCandidates = [];
  let abbrevMap = {};

  let currentTab = 'explore';
  let searchQuery = '';
  let selectedPos = 'Dhammaan';
  let selectedLetter = null;
  let visibleLimit = PAGE_SIZE;
  let currentFiltered = [];
  let wotdWord = null;
  let wotdOffsetBoost = 0;
  let detailStack = [];
  let suggestType = 'Saxid';

  let activeGame = 'ereyle';
  let ereyleState = {
    mode: 'daily',
    target: null,
    epochDay: todayEpochDay(),
    guesses: [],
    evaluated: [],
    input: '',
    finished: false,
    won: false,
    showClue: false,
    feedback: ''
  };
  let quizState = {
    mode: 'daily',
    question: null,
    selectedIdx: null
  };

  const $ = (id) => document.getElementById(id);

  function el(tag, attrs = {}, children = []) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
      if (v === null || v === undefined || v === false) continue;
      if (k === 'className') node.className = v;
      else if (k === 'text') node.textContent = v;
      else if (k.startsWith('on') && typeof v === 'function') {
        node.addEventListener(k.slice(2).toLowerCase(), v);
      } else {
        node.setAttribute(k, v === true ? '' : String(v));
      }
    }
    for (const child of children) {
      if (child === null || child === undefined || child === false) continue;
      node.appendChild(typeof child === 'string' ? document.createTextNode(child) : child);
    }
    return node;
  }

  let toastTimer = null;
  function showToast(msg) {
    const toast = $('toast');
    toast.textContent = msg;
    toast.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.add('hidden'), 2600);
  }

  function todayEpochDay() {
    return Math.floor(Date.now() / 86_400_000);
  }

  function stripPunct(raw) {
    return String(raw || '').trim().replace(/^[^\p{L}\p{N}']+|[^\p{L}\p{N}']+$/gu, '').trim();
  }

  function normalizeSomali(raw) {
    return stripPunct(raw)
      .replace(/[’‘`]/g, "'")
      .replace(/[¹²³⁴⁵⁶⁷⁸⁹⁰]+|\s*\(\d+\)\s*$/g, '')
      .normalize('NFD')
      .replace(/\p{Mn}+/gu, '')
      .toLowerCase()
      .replace(/\s+/g, ' ')
      .trim();
  }

  function foldSomali(raw) {
    return normalizeSomali(raw)
      .replace(/([aeiou])\1+/g, '$1')
      .replace(/['\-\s]/g, '');
  }

  function generateStems(raw) {
    const norm = normalizeSomali(raw);
    if (!norm) return [];
    const stems = new Set([norm]);
    for (const suffix of SOMALI_SUFFIXES) {
      const minLen = suffix.length === 1 ? 4 : 3;
      if (norm.endsWith(suffix) && norm.length - suffix.length >= minLen) {
        const cand = norm.slice(0, -suffix.length).trim();
        if (cand) {
          stems.add(cand);
          if (cand.length >= 4 && cand[cand.length - 1] === cand[cand.length - 2]) {
            stems.add(cand.slice(0, -1));
          }
          if (suffix === 'da' || suffix === 'yada') {
            stems.add(cand + 'o');
            stems.add(cand + 'e');
          }
        }
      }
    }
    return [...stems].filter((s) => s.length >= 2);
  }

  function somaliRank(norm) {
    if (!norm) return 999;
    if (norm.length >= 2 && SOMALI_ORDER.has(norm.slice(0, 2))) {
      return SOMALI_ORDER.get(norm.slice(0, 2));
    }
    return SOMALI_ORDER.get(norm[0]) ?? 999;
  }

  function mapPosGroup(posCode) {
    const low = String(posCode || '').trim().toLowerCase();
    if (!low) return 'Erey-hawleed';
    if (low.startsWith('m.') || low === 'm') return 'Magac';
    if (low.startsWith('f.') && !low.startsWith('fk')) return 'Fal';
    if (low.startsWith('fk') || low.includes('.fk')) return 'Falkaab';
    if (low.startsWith('s.') || low === 's' || low.endsWith('.kh')) return 'Sifo';
    return 'Erey-hawleed';
  }

  function expandGrammar(posCode) {
    const clean = String(posCode || '').trim();
    if (!clean) return 'Qaamuus';
    const tokens = clean.split(/[.\/\s]+/).map((t) => t.replace(/\d+$/, '').trim()).filter(Boolean);
    const parts = [...new Set(tokens.map((t) => abbrevMap[t]?.split('·')[0]?.trim()).filter(Boolean))];
    return parts.length ? `${parts.join(' · ')} (${clean})` : clean;
  }

  function seededRandom(seed) {
    let s = (seed >>> 0) || 1;
    return () => {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 4294967296;
    };
  }

  function extractStructured(word) {
    const rawParts = word.definitionSo.split(/(?<=[.!?])\s+|\n+/).map((s) => s.trim()).filter(Boolean);
    const sentences = [];
    for (let i = 0; i < rawParts.length; i++) {
      if (rawParts[i].toLowerCase() === 'tus.' && i + 1 < rawParts.length) {
        sentences.push(`${rawParts[i]} ${rawParts[i + 1]}`);
        i++;
      } else {
        sentences.push(rawParts[i]);
      }
    }
    const proverbs = [];
    if (word.exampleSo) proverbs.push(word.exampleSo);
    const isLit = /suug|maah/i.test(word.posCode);
    for (const s of sentences) {
      const low = s.toLowerCase();
      if (
        isLit || low.includes('(suug') || low.includes('(maah') || low.includes('(riw') ||
        low.includes('maahmaah') || low.includes('gabay') || low.includes('maanso') ||
        low.includes('oraah') || low.startsWith('tus.') || low.includes(' tus.')
      ) {
        const cleaned = s.replace(/^Tus\.:?\s*/i, '').trim();
        if (cleaned && !proverbs.includes(cleaned)) proverbs.push(cleaned);
      }
    }
    const antonyms = sentences.filter((s) => /liddi|lid ku ah|lid:|caksi|ka\s?soo horjeed|iska soo horjeed/i.test(s));
    const dialects = [];
    for (const s of sentences) {
      const low = s.toLowerCase();
      let region = null;
      if (low.includes('waqooyi') || low.includes('woqooyi') || low.includes('(waq')) region = 'Waqooyi';
      else if (low.includes('maay')) region = 'Maay';
      else if (/koonfur|koofur|xamar|banaadir|marka|kismaayo/.test(low)) region = 'Koonfur';
      else if (/afguri|lahjad|degaan/.test(low)) region = 'Lahjad / Deegaan';
      if (region) dialects.push({ region, note: s });
    }
    return { proverbs, antonyms, dialects };
  }

  function buildClickableText(text, className = 'scaled-text') {
    const p = el('p', { className });
    const chunks = String(text || '').split(/(\s+)/);
    for (const chunk of chunks) {
      if (!chunk) continue;
      if (/^\s+$/.test(chunk)) {
        p.appendChild(document.createTextNode(chunk));
        continue;
      }
      const clean = stripPunct(chunk);
      if (clean.length >= 2 && /\p{L}/u.test(clean)) {
        p.appendChild(
          el('button', {
            type: 'button',
            className: 'somali-word-link',
            text: chunk,
            onClick: (ev) => {
              ev.stopPropagation();
              openWordByText(clean);
            }
          })
        );
      } else {
        p.appendChild(document.createTextNode(chunk));
      }
    }
    return p;
  }

  function findWordByText(raw) {
    const norm = normalizeSomali(raw);
    if (!norm) return null;
    if (wordsByNorm.has(norm)) return wordsByNorm.get(norm);
    for (const stem of generateStems(norm)) {
      if (wordsByNorm.has(stem)) return wordsByNorm.get(stem);
    }
    const folded = foldSomali(norm);
    if (folded.length >= 2 && wordsByFolded.has(folded)) {
      return wordsByFolded.get(folded);
    }
    return null;
  }

  function openWordByText(raw) {
    const found = findWordByText(raw);
    if (found) {
      openWordDetail(found.id);
    } else {
      detailStack = [];
      $('detailOverlay').classList.add('hidden');
      searchQuery = stripPunct(raw);
      selectedLetter = null;
      selectedPos = 'Dhammaan';
      $('searchInput').value = searchQuery;
      $('clearSearchBtn').classList.toggle('hidden', !searchQuery);
      switchTab('explore');
      renderFilters();
      applySearchAndRender();
      showToast(`Lama helin "${searchQuery}" toos ah — waa la raadinayaa`);
    }
  }

  function copyText(text, msg) {
    if (navigator.clipboard?.writeText) {
      navigator.clipboard.writeText(text).then(() => showToast(msg)).catch(() => fallbackCopy(text, msg));
    } else {
      fallbackCopy(text, msg);
    }
  }

  function fallbackCopy(text, msg) {
    const ta = document.createElement('textarea');
    ta.value = text;
    document.body.appendChild(ta);
    ta.select();
    try {
      document.execCommand('copy');
      showToast(msg);
    } catch {
      showToast('Koobiyayntu way fashilantay');
    }
    ta.remove();
  }

  function toggleBookmark(id) {
    const idx = store.bookmarks.indexOf(id);
    if (idx >= 0) {
      store.bookmarks.splice(idx, 1);
      showToast('Ereyga waa laga saaray Kaydka');
    } else {
      store.bookmarks.unshift(id);
      showToast('Ereyga waxaa lagu daray Kaydka');
    }
    saveStore();
    renderWotd();
    renderWordList();
    renderBookmarks();
    if (detailStack.length) renderDetailSheet();
  }

  function recordWordView(word) {
    store.wordHistory = [
      { id: word.id, word: word.word, pos: word.partOfSpeech, preview: word.definitionSo.slice(0, 120), at: Date.now() },
      ...store.wordHistory.filter((h) => h.id !== word.id)
    ].slice(0, 80);
    saveStore();
  }

  function recordSearch(q) {
    const clean = q.trim();
    if (clean.length < 2) return;
    store.searchHistory = [clean, ...store.searchHistory.filter((s) => s.toLowerCase() !== clean.toLowerCase())].slice(0, 30);
    saveStore();
  }

  // ---- Filtering & Uncapped Pagination ----
  function computeFiltered() {
    const qNorm = normalizeSomali(searchQuery);
    const pos = selectedPos !== 'Dhammaan' ? selectedPos : null;

    if (!qNorm) {
      const letterLow = selectedLetter ? selectedLetter.toLowerCase() : null;
      const exclude = letterLow === 'd' ? 'dh' : letterLow === 'k' ? 'kh' : letterLow === 's' ? 'sh' : null;
      return allWords.filter((w) => {
        if (pos && w.partOfSpeech !== pos) return false;
        if (letterLow) {
          if (!w.norm.startsWith(letterLow)) return false;
          if (exclude && w.norm.startsWith(exclude)) return false;
        }
        return true;
      });
    }

    const stems = generateStems(qNorm);
    const foldedQ = foldSomali(qNorm);
    const matches = [];
    for (const w of allWords) {
      if (pos && w.partOfSpeech !== pos) continue;
      let score = -1;
      if (w.norm === qNorm) score = 0;
      else if (stems.includes(w.norm)) score = 1;
      else if (w.folded === foldedQ) score = 2;
      else if (w.norm.startsWith(qNorm)) score = 3;
      else if (stems.some((s) => w.norm.startsWith(s))) score = 4;
      else if (foldedQ && w.folded.startsWith(foldedQ)) score = 5;
      else if (w.norm.includes(qNorm)) score = 6;
      else if (w.synLower.includes(qNorm)) score = 7;
      else if (w.defLower.includes(qNorm)) score = 8;
      if (score >= 0) matches.push({ w, score });
    }
    matches.sort((a, b) => a.score - b.score || a.w.rank - b.w.rank || a.w.norm.localeCompare(b.w.norm));
    return matches.map((m) => m.w);
  }

  function applySearchAndRender() {
    currentFiltered = computeFiltered();
    renderWotd();
    renderWordList();
  }

  // ---- Rendering ----
  function renderFilters() {
    const posWrap = $('posChips');
    posWrap.textContent = '';
    for (const opt of POS_OPTIONS) {
      posWrap.appendChild(
        el('button', {
          type: 'button',
          className: `chip-btn${selectedPos === opt ? ' active' : ''}`,
          text: opt,
          onClick: () => {
            selectedPos = opt;
            visibleLimit = PAGE_SIZE;
            renderFilters();
            applySearchAndRender();
          }
        })
      );
    }

    const alphaWrap = $('alphabetStrip');
    alphaWrap.textContent = '';
    for (const letter of SOMALI_ALPHABET) {
      alphaWrap.appendChild(
        el('button', {
          type: 'button',
          className: `letter-btn${selectedLetter === letter ? ' active' : ''}`,
          text: letter,
          onClick: () => {
            selectedLetter = selectedLetter === letter ? null : letter;
            visibleLimit = PAGE_SIZE;
            renderFilters();
            applySearchAndRender();
          }
        })
      );
    }
  }

  function renderWotd() {
    const card = $('wotdCard');
    if (searchQuery.trim() || selectedLetter || !wotdWord) {
      card.classList.add('hidden');
      return;
    }
    card.classList.remove('hidden');
    card.textContent = '';
    const isSaved = store.bookmarks.includes(wotdWord.id);
    card.onclick = () => openWordDetail(wotdWord.id);

    card.appendChild(
      el('div', { className: 'wotd-top' }, [
        el('span', { className: 'wotd-tag', text: 'EREYGA MAANTA' }),
        el('div', { className: 'sheet-actions' }, [
          el('button', {
            type: 'button',
            className: 'icon-btn',
            text: '↻',
            'aria-label': 'Erey kale',
            onClick: (ev) => {
              ev.stopPropagation();
              wotdOffsetBoost += 17;
              pickWordOfDay();
              renderWotd();
            }
          }),
          el('button', {
            type: 'button',
            className: `icon-btn${isSaved ? ' bookmarked' : ''}`,
            text: isSaved ? '★' : '☆',
            'aria-label': 'Kaydi ereyga',
            onClick: (ev) => {
              ev.stopPropagation();
              toggleBookmark(wotdWord.id);
            }
          })
        ])
      ])
    );

    card.appendChild(el('h2', { className: 'wotd-word', text: wotdWord.word }));
    card.appendChild(
      el('div', { className: 'meta-row' }, [
        el('span', { className: 'pos-pill', text: wotdWord.posCode || wotdWord.partOfSpeech }),
        el('span', { className: 'phonetic', text: wotdWord.phonetic })
      ])
    );
    const defEl = buildClickableText(wotdWord.definitionSo, 'scaled-text');
    defEl.style.marginTop = '10px';
    card.appendChild(defEl);

    card.appendChild(
      el('div', { className: 'row-actions' }, [
        el('button', {
          type: 'button',
          className: 'btn-primary',
          text: 'Koobiyee',
          onClick: (ev) => {
            ev.stopPropagation();
            copyText(`${wotdWord.word} (${wotdWord.partOfSpeech}) ${wotdWord.phonetic}\n${wotdWord.definitionSo}`, 'Ereyga waa la koobiyeeyay');
          }
        }),
        el('button', {
          type: 'button',
          className: 'btn-tonal',
          text: 'Faahfaahin',
          onClick: (ev) => {
            ev.stopPropagation();
            openWordDetail(wotdWord.id);
          }
        })
      ])
    );
  }

  function createWordCard(word) {
    const isSaved = store.bookmarks.includes(word.id);
    const headLabel = word.senseNumber ? `${word.word} (${word.senseNumber})` : word.word;
    const defEl = buildClickableText(word.definitionSo, 'word-card-def scaled-text');

    return el('article', {
      className: `word-card${isSaved ? ' bookmarked' : ''}`,
      onClick: () => openWordDetail(word.id)
    }, [
      el('div', { className: 'word-card-head' }, [
        el('div', { className: 'word-card-title-wrap' }, [
          el('div', { className: 'word-card-title-row' }, [
            el('h3', { className: 'word-card-title', text: headLabel }),
            el('span', { className: 'pos-pill', text: word.posCode || word.partOfSpeech })
          ]),
          el('span', { className: 'phonetic', text: word.phonetic })
        ]),
        el('div', { className: 'sheet-actions' }, [
          el('button', {
            type: 'button',
            className: 'icon-btn',
            text: '⧉',
            'aria-label': `Koobiyee ${word.word}`,
            onClick: (ev) => {
              ev.stopPropagation();
              copyText(`${word.word}: ${word.definitionSo}`, `La koobiyeeyay: ${word.word}`);
            }
          }),
          el('button', {
            type: 'button',
            className: `icon-btn${isSaved ? ' bookmarked' : ''}`,
            text: isSaved ? '★' : '☆',
            'aria-label': isSaved ? 'Ka saar kaydka' : 'Kaydi',
            onClick: (ev) => {
              ev.stopPropagation();
              toggleBookmark(word.id);
            }
          })
        ])
      ]),
      defEl
    ]);
  }

  function renderWordList() {
    const totalFiltered = currentFiltered.length;
    const slice = currentFiltered.slice(0, visibleLimit);
    const fmt = (n) => n.toLocaleString('en-US');

    const meta = $('resultsMeta');
    meta.textContent = '';
    const label = searchQuery.trim()
      ? `Natiijooyinka "${searchQuery.trim()}" (${fmt(totalFiltered)})`
      : selectedLetter
        ? `Xarafka "${selectedLetter}" (${fmt(totalFiltered)})`
        : `Ereyada Qaamuuska (${fmt(totalFiltered)})`;
    meta.appendChild(el('span', { text: label }));
    if (slice.length < totalFiltered) {
      meta.appendChild(el('span', { className: 'small', text: `${fmt(slice.length)} / ${fmt(totalFiltered)}` }));
    }

    const list = $('wordList');
    list.textContent = '';
    if (!slice.length && allWords.length) {
      list.appendChild(
        el('div', { className: 'card empty-state' }, [
          el('h3', { text: 'Erey lama helin' }),
          el('p', { className: 'muted', text: 'Isku day inaad raadiso erey kale ama nadiifi shaandhada xarfaha.' })
        ])
      );
    } else {
      const frag = document.createDocumentFragment();
      for (const w of slice) frag.appendChild(createWordCard(w));
      list.appendChild(frag);
    }

    const btn = $('loadMoreBtn');
    if (slice.length < totalFiltered) {
      btn.classList.remove('hidden');
      btn.textContent = `Soo rar 100 kale (${fmt(slice.length)} / ${fmt(totalFiltered)})`;
    } else {
      btn.classList.add('hidden');
    }
  }

  function renderBookmarks() {
    const list = $('bookmarksList');
    list.textContent = '';
    $('bookmarkCountBadge').textContent = `${store.bookmarks.length} kaydsan`;
    const items = store.bookmarks.map((id) => wordById.get(id)).filter(Boolean);
    if (!items.length) {
      list.appendChild(
        el('div', { className: 'card empty-state' }, [
          el('h3', { text: 'Weli erey ma aadan kaydin' }),
          el('p', { className: 'muted', text: 'Taabo calaamadda kaydinta (☆) ee erey kasta.' })
        ])
      );
      return;
    }
    for (const w of items) list.appendChild(createWordCard(w));
  }

  function renderHistory() {
    const sWrap = $('searchHistorySection');
    sWrap.textContent = '';
    if (store.searchHistory.length) {
      const row = el('div', { className: 'chip-strip wrap-strip' });
      for (const q of store.searchHistory) {
        row.appendChild(
          el('button', {
            type: 'button',
            className: 'chip-btn',
            text: q,
            onClick: () => {
              searchQuery = q;
              $('searchInput').value = q;
              $('clearSearchBtn').classList.remove('hidden');
              switchTab('explore');
              applySearchAndRender();
            }
          })
        );
      }
      sWrap.appendChild(el('p', { className: 'section-label', text: 'RAADINTII U DAMBAYSAY' }));
      sWrap.appendChild(row);
    }

    const list = $('wordHistoryList');
    list.textContent = '';
    if (!store.wordHistory.length && !store.searchHistory.length) {
      list.appendChild(
        el('div', { className: 'card empty-state' }, [
          el('h3', { text: 'Taariikhdu way madhan tahay' }),
          el('p', { className: 'muted', text: 'Ereyada iyo raadinta aad samayso halkan bay ka muuqanayaan.' })
        ])
      );
      return;
    }
    for (const item of store.wordHistory) {
      const w = wordById.get(item.id);
      if (w) list.appendChild(createWordCard(w));
    }
  }

  function renderSuggestionsQueue() {
    const wrap = $('suggestionsQueueWrap');
    wrap.textContent = '';
    if (!store.suggestions.length) return;
    wrap.appendChild(el('p', { className: 'section-label', text: `LIISKA OFFLINE (${store.suggestions.length})` }));
    for (const item of store.suggestions) {
      wrap.appendChild(
        el('div', { className: 'suggestion-item' }, [
          el('div', { style: 'min-width:0;flex:1;' }, [
            el('strong', { text: `${item.word} • ${item.type}` }),
            el('p', { className: 'muted', text: item.details })
          ]),
          el('button', {
            type: 'button',
            className: 'icon-btn',
            text: '✕',
            'aria-label': `Tirtir ${item.word}`,
            onClick: () => {
              store.suggestions = store.suggestions.filter((s) => s.id !== item.id);
              saveStore();
              renderSuggestionsQueue();
            }
          })
        ])
      );
    }
  }

  // ---- Detail Modal ----
  function openWordDetail(id) {
    const word = wordById.get(id);
    if (!word) return;
    if (detailStack[detailStack.length - 1] !== id) detailStack.push(id);
    recordWordView(word);
    $('detailOverlay').classList.remove('hidden');
    renderDetailSheet();
  }

  function renderDetailSheet() {
    const id = detailStack[detailStack.length - 1];
    const word = wordById.get(id);
    if (!word) return;

    $('detailCategory').textContent = word.category;
    const badge = $('detailStackBadge');
    if (detailStack.length > 1) {
      badge.textContent = `#${detailStack.length}`;
      badge.classList.remove('hidden');
    } else {
      badge.classList.add('hidden');
    }
    const isSaved = store.bookmarks.includes(word.id);
    const bmBtn = $('detailBookmarkBtn');
    bmBtn.textContent = isSaved ? '★' : '☆';
    bmBtn.classList.toggle('bookmarked', isSaved);
    bmBtn.onclick = () => toggleBookmark(word.id);

    $('detailSuggestBtn').onclick = () => openSuggestModal(word.word, 'Saxid');
    $('detailShareBtn').onclick = () => {
      const text = `${word.word} (${word.partOfSpeech}) ${word.phonetic}\n\n${word.definitionSo}`;
      if (navigator.share) navigator.share({ title: word.word, text }).catch(() => copyText(text, 'Waa la koobiyeeyay'));
      else copyText(text, 'Ereyga waa la koobiyeeyay');
    };

    const body = $('detailBody');
    body.textContent = '';

    body.appendChild(
      el('div', {}, [
        el('div', { className: 'meta-row' }, [
          el('span', { className: 'pos-pill', text: word.posCode || word.partOfSpeech }),
          word.senseNumber ? el('span', { className: 'mini-badge', text: `Macne #${word.senseNumber}` }) : null
        ]),
        el('h2', { className: 'detail-headword', text: word.word }),
        el('p', { className: 'phonetic', text: word.phonetic }),
        word.inflections ? el('p', { className: 'muted', text: `Qaab-dhismeedka: ${word.inflections}` }) : null
      ])
    );

    body.appendChild(
      el('div', { className: 'row-actions', style: 'margin-top:0' }, [
        el('button', { type: 'button', className: 'btn-tonal', text: 'Koobiyee Ereyga', onClick: () => copyText(word.word, 'Ereyga waa la koobiyeeyay') }),
        el('button', { type: 'button', className: 'btn-tonal', text: 'Koobiyee Macnaha', onClick: () => copyText(word.definitionSo, 'Macnaha waa la koobiyeeyay') }),
        el('button', { type: 'button', className: 'btn-outlined', text: 'Koobiyee Dhammaan', onClick: () => copyText(`${word.word} (${word.partOfSpeech}) ${word.phonetic}\n${word.definitionSo}`, 'Dhammaan waa la koobiyeeyay') })
      ])
    );

    body.appendChild(
      el('div', { className: 'card' }, [
        el('p', { className: 'section-label', text: 'QEEXIDDA AF-SOOMAALIGA • TAABO EREY KASTA' }),
        buildClickableText(word.definitionSo, 'scaled-text')
      ])
    );

    const structured = extractStructured(word);
    const proverbsCard = el('div', { className: 'card' }, [
      el('p', { className: 'section-label', text: 'MAAHMAAHYO & SUUGAAN' })
    ]);
    if (structured.proverbs.length) {
      for (const line of structured.proverbs) {
        const lineEl = buildClickableText(`“${line}”`, 'scaled-text');
        lineEl.style.fontStyle = 'italic';
        proverbsCard.appendChild(lineEl);
      }
    } else {
      proverbsCard.appendChild(el('p', { className: 'muted', text: 'Weli maahmaah looguma xirin ereygan.' }));
      proverbsCard.appendChild(
        el('button', {
          type: 'button',
          className: 'btn-outlined',
          style: 'margin-top:10px',
          text: 'Ku dar Maahmaah',
          onClick: () => openSuggestModal(word.word, 'Maahmaah')
        })
      );
    }
    body.appendChild(proverbsCard);

    if (word.synonyms.length || word.seeAlso.length || structured.antonyms.length || structured.dialects.length) {
      const relCard = el('div', { className: 'card' }, [
        el('p', { className: 'section-label', text: 'EREYO ISKU MACNE AH, LID AH & LAHJADO' })
      ]);
      if (word.synonyms.length) {
        relCard.appendChild(el('p', { className: 'muted small', text: 'Isku macne ah' }));
        const row = el('div', { className: 'chip-strip wrap-strip' });
        for (const s of word.synonyms) {
          row.appendChild(el('button', { type: 'button', className: 'chip-btn', text: s, onClick: () => openWordByText(s) }));
        }
        relCard.appendChild(row);
      }
      if (word.seeAlso.length) {
        relCard.appendChild(el('p', { className: 'muted small', style: 'margin-top:10px', text: 'Eeg sidoo kale (Asalka)' }));
        const row = el('div', { className: 'chip-strip wrap-strip' });
        for (const r of word.seeAlso) {
          row.appendChild(el('button', { type: 'button', className: 'chip-btn', text: r, onClick: () => openWordByText(r) }));
        }
        relCard.appendChild(row);
      }
      if (structured.antonyms.length) {
        relCard.appendChild(el('p', { className: 'muted small', style: 'margin-top:10px;color:var(--error)', text: 'Lid ah / Ka soo horjeeda' }));
        for (const ant of structured.antonyms) relCard.appendChild(buildClickableText(ant, 'scaled-text'));
      }
      if (structured.dialects.length) {
        relCard.appendChild(el('p', { className: 'muted small', style: 'margin-top:10px;color:var(--secondary)', text: 'Lahjadaha & Deegaanka' }));
        for (const d of structured.dialects) {
          relCard.appendChild(
            el('div', { className: 'sample-reading', style: 'margin-top:6px' }, [
              el('span', { className: 'pos-pill', text: d.region }),
              buildClickableText(d.note, 'scaled-text')
            ])
          );
        }
      }
      body.appendChild(relCard);
    }

    body.appendChild(
      el('button', {
        type: 'button',
        className: 'btn-outlined full-width',
        text: 'Soo jeedi erey ama saxid',
        onClick: () => openSuggestModal(word.word, 'Saxid')
      })
    );
  }

  function openSuggestModal(initialWord = '', initialType = 'Saxid') {
    suggestType = initialType;
    $('suggestWordInput').value = initialWord;
    $('suggestDetailsInput').value = '';
    for (const btn of $('suggestTypeChips').querySelectorAll('button')) {
      btn.classList.toggle('active', btn.dataset.type === initialType);
    }
    $('suggestOverlay').classList.remove('hidden');
  }

  // ---- EreyLe Halxidhaale ----
  function evaluateWordle(guessRaw, targetRaw) {
    const g = guessRaw.toUpperCase();
    const t = targetRaw.toUpperCase();
    const len = t.length;
    const states = Array(len).fill('absent');
    const rem = {};
    for (let i = 0; i < len; i++) {
      if (g[i] === t[i]) states[i] = 'correct';
      else rem[t[i]] = (rem[t[i]] || 0) + 1;
    }
    for (let i = 0; i < len; i++) {
      if (states[i] === 'correct') continue;
      if (rem[g[i]] > 0) {
        states[i] = 'present';
        rem[g[i]]--;
      }
    }
    return states.map((state, i) => ({ letter: g[i] || ' ', state }));
  }

  function loadEreyLe(mode) {
    if (!fiveLetterCandidates.length) return;
    const day = todayEpochDay();
    let target;
    if (mode === 'daily') {
      const idx = (((day * 53 + 19) % fiveLetterCandidates.length) + fiveLetterCandidates.length) % fiveLetterCandidates.length;
      target = fiveLetterCandidates[idx];
    } else {
      target = fiveLetterCandidates[Math.floor(Math.random() * fiveLetterCandidates.length)];
    }
    const guesses = mode === 'daily' && store.ereyleDailyDay === day ? [...store.ereyleDailyGuesses] : [];
    const evaluated = guesses.map((g) => evaluateWordle(g, target.norm));
    ereyleState = {
      mode,
      target,
      epochDay: day,
      guesses,
      evaluated,
      input: '',
      finished: mode === 'daily' && store.ereyleDailyDay === day && store.ereyleDailyFinished,
      won: mode === 'daily' && store.ereyleDailyDay === day && store.ereyleDailyWon,
      showClue: false,
      feedback: ''
    };
    renderEreyLe();
  }

  function submitEreyLe() {
    if (ereyleState.finished || !ereyleState.target) return;
    const guess = ereyleState.input.trim().toLowerCase();
    if (guess.length < 5) {
      ereyleState.feedback = 'Fadlan geli 5 xaraf';
      renderEreyLe();
      return;
    }
    if (guess !== ereyleState.target.norm && !wordsByNorm.has(guess)) {
      ereyleState.feedback = `Ereygan "${guess}" kuma jiro Qaamuuska`;
      renderEreyLe();
      return;
    }
    const row = evaluateWordle(guess, ereyleState.target.norm);
    ereyleState.guesses.push(guess);
    ereyleState.evaluated.push(row);
    ereyleState.input = '';
    const won = guess === ereyleState.target.norm;
    const finished = won || ereyleState.guesses.length >= 6;
    ereyleState.won = won;
    ereyleState.finished = finished;
    ereyleState.feedback = '';

    if (finished) {
      store.ereylePlayed += 1;
      if (won) {
        store.ereyleWon += 1;
        store.ereyleStreak += 1;
        store.ereyleBest = Math.max(store.ereyleBest, store.ereyleStreak);
      } else {
        store.ereyleStreak = 0;
      }
      if (ereyleState.mode === 'daily') {
        store.ereyleDailyDay = ereyleState.epochDay;
        store.ereyleDailyGuesses = [...ereyleState.guesses];
        store.ereyleDailyFinished = true;
        store.ereyleDailyWon = won;
      }
      saveStore();
    } else if (ereyleState.mode === 'daily') {
      store.ereyleDailyDay = ereyleState.epochDay;
      store.ereyleDailyGuesses = [...ereyleState.guesses];
      store.ereyleDailyFinished = false;
      store.ereyleDailyWon = false;
      saveStore();
    }
    renderEreyLe();
  }

  function renderEreyLe() {
    const wrap = $('ereyleContainer');
    wrap.textContent = '';
    if (!ereyleState.target) {
      wrap.appendChild(el('div', { className: 'card empty-state', text: 'Diyaarinta EreyLe Halxidhaale…' }));
      return;
    }

    const winPct = store.ereylePlayed ? Math.round((store.ereyleWon / store.ereylePlayed) * 100) : 0;
    wrap.appendChild(
      el('div', { className: 'stats-row' }, [
        el('div', { className: 'stat-tile' }, [el('div', { className: 'stat-value', text: String(store.ereyleStreak) }), el('div', { className: 'stat-label', text: 'Taxane' })]),
        el('div', { className: 'stat-tile' }, [el('div', { className: 'stat-value', text: String(store.ereyleBest) }), el('div', { className: 'stat-label', text: 'Rikoorka' })]),
        el('div', { className: 'stat-tile' }, [el('div', { className: 'stat-value', text: store.ereylePlayed ? `${winPct}%` : '—' }), el('div', { className: 'stat-label', text: 'Guul' })])
      ])
    );

    wrap.appendChild(
      el('div', { className: 'segmented-row' }, [
        el('button', { type: 'button', className: `seg-btn${ereyleState.mode === 'daily' ? ' active' : ''}`, text: 'Maalinle', onClick: () => loadEreyLe('daily') }),
        el('button', { type: 'button', className: `seg-btn${ereyleState.mode === 'practice' ? ' active' : ''}`, text: 'Tababar', onClick: () => loadEreyLe('practice') })
      ])
    );

    wrap.appendChild(
      el('div', { className: 'app-header' }, [
        el('div', {}, [
          el('strong', { text: 'EreyLe Halxidhaale' }),
          el('p', { className: 'muted', text: 'Qiyaas erey 5 xaraf ah (6 isku day)' })
        ]),
        el('button', {
          type: 'button',
          className: 'btn-outlined',
          text: ereyleState.showClue ? 'Qari' : 'Tilmaan',
          onClick: () => {
            ereyleState.showClue = !ereyleState.showClue;
            renderEreyLe();
          }
        })
      ])
    );

    if (ereyleState.showClue) {
      const targetWord = ereyleState.target;
      const escaped = targetWord.word.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      const masked = targetWord.definitionSo.split('\n')[0].replace(new RegExp(escaped, 'gi'), '_____').slice(0, 150);
      wrap.appendChild(
        el('div', { className: 'clue-box' }, [
          el('p', { className: 'section-label', text: `HALXIDHAALE • ${targetWord.partOfSpeech.toUpperCase()}` }),
          el('p', { className: 'scaled-text', style: 'margin:0', text: masked })
        ])
      );
    }

    if (ereyleState.feedback && !ereyleState.finished) {
      wrap.appendChild(el('div', { className: 'feedback-banner', text: ereyleState.feedback }));
    }

    // Board
    const board = el('div', { className: 'ereyle-board' });
    for (let r = 0; r < 6; r++) {
      const rowEl = el('div', { className: 'ereyle-row' });
      const evalRow = ereyleState.evaluated[r];
      const isCur = r === ereyleState.evaluated.length && !ereyleState.finished;
      for (let c = 0; c < 5; c++) {
        const tile = evalRow?.[c];
        const ch = tile ? tile.letter : isCur ? (ereyleState.input[c] || '') : '';
        const cls = tile ? `ereyle-tile ${tile.state}` : ch ? 'ereyle-tile filled' : 'ereyle-tile';
        rowEl.appendChild(el('div', { className: cls, text: ch }));
      }
      board.appendChild(rowEl);
    }
    wrap.appendChild(board);

    if (ereyleState.finished) {
      const t = ereyleState.target;
      wrap.appendChild(
        el('div', { className: `card result-card ${ereyleState.won ? 'win' : 'loss'}` }, [
          el('strong', { text: ereyleState.won ? `Guul! "${t.word.toUpperCase()}" (${ereyleState.guesses.length}/6)` : `Ereygu wuxuu ahaa: ${t.word.toUpperCase()}` }),
          el('p', { className: 'scaled-text', style: 'margin:8px 0', text: t.definitionSo }),
          el('div', { className: 'row-actions', style: 'margin-top:8px' }, [
            el('button', { type: 'button', className: 'btn-outlined flex-1', text: 'Fur Ereyga', onClick: () => openWordDetail(t.id) }),
            el('button', {
              type: 'button',
              className: 'btn-outlined',
              text: 'La Wadaag',
              onClick: () => {
                const grid = ereyleState.evaluated.map((row) =>
                  row.map((tile) => (tile.state === 'correct' ? '🟩' : tile.state === 'present' ? '🟨' : '⬛')).join('')
                ).join('\n');
                const shareTxt = `EreyLe Halxidhaale (${ereyleState.mode === 'daily' ? 'Maalinle' : 'Tababar'}) ${ereyleState.won ? ereyleState.guesses.length : 'X'}/6\n${grid}\n\nQaamuus Af-Soomaali`;
                copyText(shareTxt, 'Natiijada waa la koobiyeeyay');
              }
            }),
            el('button', {
              type: 'button',
              className: 'btn-primary full-width',
              text: ereyleState.mode === 'daily' ? 'Tababar Halxidhaale Kale' : 'Erey Kale',
              onClick: () => loadEreyLe('practice')
            })
          ])
        ])
      );
    }

    // Keyboard state priorities
    const prio = { unused: 0, absent: 1, present: 2, correct: 3 };
    const keyState = {};
    for (const row of ereyleState.evaluated) {
      for (const tile of row) {
        const k = tile.letter.toUpperCase();
        if (!keyState[k] || prio[tile.state] > prio[keyState[k]]) keyState[k] = tile.state;
      }
    }

    const kb = el('div', { className: 'ereyle-kb' });
    const makeKey = (ch) => el('button', {
      type: 'button',
      className: `kb-key ${keyState[ch] || ''}`,
      text: ch,
      disabled: ereyleState.finished,
      onClick: () => {
        if (!ereyleState.finished && ereyleState.input.length < 5) {
          ereyleState.input += ch;
          ereyleState.feedback = '';
          renderEreyLe();
        }
      }
    });

    kb.appendChild(el('div', { className: 'kb-row' }, KB_ROW_1.map(makeKey)));
    kb.appendChild(el('div', { className: 'kb-row' }, KB_ROW_2.map(makeKey)));
    kb.appendChild(
      el('div', { className: 'kb-row' }, [
        el('button', { type: 'button', className: 'kb-key wide enter-key', text: '✓', disabled: ereyleState.finished, onClick: submitEreyLe }),
        ...KB_ROW_3.map(makeKey),
        el('button', {
          type: 'button',
          className: 'kb-key wide',
          text: '⌫',
          disabled: ereyleState.finished,
          onClick: () => {
            if (!ereyleState.finished && ereyleState.input.length) {
              ereyleState.input = ereyleState.input.slice(0, -1);
              ereyleState.feedback = '';
              renderEreyLe();
            }
          }
        })
      ])
    );
    wrap.appendChild(kb);

    wrap.appendChild(
      el('div', { className: 'legend-row' }, [
        el('span', { className: 'legend-item' }, [el('span', { className: 'legend-dot', style: 'background:var(--secondary)' }), 'Meel sax ah']),
        el('span', { className: 'legend-item' }, [el('span', { className: 'legend-dot', style: 'background:var(--primary)' }), 'Wuu ku jiraa']),
        el('span', { className: 'legend-item' }, [el('span', { className: 'legend-dot', style: 'background:var(--surface-high)' }), 'Kuma jiro'])
      ])
    );
  }

  // ---- Qeexidda Quiz ----
  function loadQuiz(mode) {
    if (wotdCandidates.length < 4) return;
    const day = todayEpochDay();
    const rng = mode === 'daily' ? seededRandom(day * 977 + 13) : Math.random;
    const targetIdx = mode === 'daily'
      ? (((day * 37) % wotdCandidates.length) + wotdCandidates.length) % wotdCandidates.length
      : Math.floor(rng() * wotdCandidates.length);
    const target = wotdCandidates[targetIdx];
    const used = new Set([target.norm]);
    const options = [{ id: target.id, def: target.definitionSo, correct: true }];
    let guard = 0;
    while (options.length < 4 && guard < 100) {
      guard++;
      const c = wotdCandidates[Math.floor(rng() * wotdCandidates.length)];
      if (!used.has(c.norm) && c.definitionSo.length >= 16) {
        used.add(c.norm);
        options.push({ id: c.id, def: c.definitionSo, correct: false });
      }
    }
    options.sort(() => rng() - 0.5);
    const alreadyDone = mode === 'daily' && store.quizDailyDay === day;
    quizState = {
      mode,
      question: { target, options, day },
      selectedIdx: alreadyDone ? options.findIndex((o) => o.correct) : null
    };
    renderQuiz();
  }

  function renderQuiz() {
    const wrap = $('qeexiddaContainer');
    wrap.textContent = '';
    if (!quizState.question) return;
    const acc = store.quizPlayed ? Math.round((store.quizCorrect / store.quizPlayed) * 100) : 0;

    wrap.appendChild(
      el('div', { className: 'stats-row' }, [
        el('div', { className: 'stat-tile' }, [el('div', { className: 'stat-value', text: String(store.quizStreak) }), el('div', { className: 'stat-label', text: 'Taxane' })]),
        el('div', { className: 'stat-tile' }, [el('div', { className: 'stat-value', text: String(store.quizBest) }), el('div', { className: 'stat-label', text: 'Rikoorka' })]),
        el('div', { className: 'stat-tile' }, [el('div', { className: 'stat-value', text: store.quizPlayed ? `${acc}%` : '—' }), el('div', { className: 'stat-label', text: 'Saxnaan' })])
      ])
    );

    wrap.appendChild(
      el('div', { className: 'segmented-row' }, [
        el('button', { type: 'button', className: `seg-btn${quizState.mode === 'daily' ? ' active' : ''}`, text: 'Tartanka Maanta', onClick: () => loadQuiz('daily') }),
        el('button', { type: 'button', className: `seg-btn${quizState.mode === 'practice' ? ' active' : ''}`, text: 'Tababar Joogto ah', onClick: () => loadQuiz('practice') })
      ])
    );

    const { target, options, day } = quizState.question;
    const answered = quizState.selectedIdx !== null;

    wrap.appendChild(
      el('div', { className: 'card' }, [
        el('span', { className: 'wotd-tag', text: quizState.mode === 'daily' ? 'EREYGA MAANTA' : 'SU\'AAL CUSUB' }),
        el('h2', { className: 'wotd-word', text: target.word }),
        el('p', { className: 'phonetic', text: target.phonetic }),
        el('p', { className: 'muted', style: 'margin-top:8px', text: 'Dooro qeexidda saxda ah ee ereygan:' })
      ])
    );

    const letters = ['A', 'B', 'C', 'D'];
    options.forEach((opt, i) => {
      const cls = ['quiz-option'];
      if (answered) {
        if (opt.correct) cls.push('correct');
        else if (quizState.selectedIdx === i) cls.push('wrong');
      }
      wrap.appendChild(
        el('button', {
          type: 'button',
          className: cls.join(' '),
          disabled: answered,
          onClick: () => {
            quizState.selectedIdx = i;
            store.quizPlayed += 1;
            if (opt.correct) {
              store.quizCorrect += 1;
              store.quizStreak += 1;
              store.quizBest = Math.max(store.quizBest, store.quizStreak);
            } else {
              store.quizStreak = 0;
            }
            if (quizState.mode === 'daily') {
              store.quizDailyDay = day;
              store.quizDailyWon = opt.correct;
            }
            saveStore();
            renderQuiz();
          }
        }, [
          el('span', { className: 'opt-letter', text: letters[i] }),
          el('span', { className: 'scaled-text', text: opt.def })
        ])
      );
    });

    if (answered) {
      wrap.appendChild(
        el('div', { className: 'row-actions', style: 'margin-top:4px' }, [
          el('button', { type: 'button', className: 'btn-outlined flex-1', text: 'Fur Ereyga', onClick: () => openWordDetail(target.id) }),
          el('button', { type: 'button', className: 'btn-primary flex-1', text: quizState.mode === 'daily' ? 'Tababar' : 'Su\'aal Kale', onClick: () => loadQuiz('practice') })
        ])
      );
    }
  }

  function pickWordOfDay() {
    if (!wotdCandidates.length) return;
    const day = todayEpochDay();
    const idx = (((day * 37 + wotdOffsetBoost) % wotdCandidates.length) + wotdCandidates.length) % wotdCandidates.length;
    wotdWord = wotdCandidates[idx];
  }

  function switchTab(tab) {
    currentTab = tab;
    for (const btn of document.querySelectorAll('.nav-item')) {
      btn.classList.toggle('active', btn.dataset.tab === tab);
    }
    for (const panel of document.querySelectorAll('.tab-panel')) {
      panel.classList.toggle('active', panel.id === `tab-${tab}`);
    }
    if (tab === 'bookmarks') renderBookmarks();
    if (tab === 'history') renderHistory();
    if (tab === 'settings') renderSuggestionsQueue();
    if (tab === 'ciyaar') {
      if (activeGame === 'ereyle') renderEreyLe();
      else renderQuiz();
    }
  }

  function applyThemeAndScale() {
    document.documentElement.dataset.theme = store.theme;
    document.documentElement.style.setProperty('--font-scale', String(store.fontScale));
    $('fontScaleSlider').value = String(store.fontScale);
    for (const btn of $('fontPresetRow').querySelectorAll('button')) {
      btn.classList.toggle('active', Math.abs(parseFloat(btn.dataset.scale) - store.fontScale) < 0.06);
    }
    for (const btn of $('themeRow').querySelectorAll('button')) {
      btn.classList.toggle('active', btn.dataset.themeChoice === store.theme);
    }
  }

  async function initData() {
    try {
      const res = await fetch('./qaamuus-data.json');
      if (!res.ok) throw new Error('HTTP ' + res.status);
      const data = await res.json();
      abbrevMap = data.ab || {};
      const entries = data.d || [];

      allWords = new Array();
      let id = 1;
      for (const raw of entries) {
        const wordStr = String(raw.h || '').trim();
        if (!wordStr) continue;
        const posCode = String(raw.p || '').trim();
        const defs = [];
        if (Array.isArray(raw.d)) {
          for (const dItem of raw.d) {
            if (Array.isArray(dItem)) defs.push(dItem.filter(Boolean).join(' '));
            else if (typeof dItem === 'string') defs.push(dItem);
          }
        }
        const synonyms = Array.isArray(raw.l) ? raw.l.filter(Boolean) : [];
        const seeAlso = Array.isArray(raw.s) ? raw.s.filter(Boolean) : [];
        const defSo = defs.length === 1
          ? defs[0]
          : defs.length > 1
            ? defs.map((d, i) => `${i + 1}. ${d}`).join('\n')
            : seeAlso.length
              ? `Eeg: ${seeAlso.join(', ')}`
              : synonyms.length
                ? `La mid ah: ${synonyms.join(', ')}`
                : `Erey Af-Soomaali ah (${posCode || 'Qaamuus'})`;

        let exampleSo = '';
        for (const d of defs) {
          const idx = d.indexOf('Tus.');
          if (idx >= 0) {
            exampleSo = d.slice(idx + 4).replace(/^[:\s]+/, '').trim();
            break;
          }
        }

        const norm = normalizeSomali(wordStr);
        const folded = foldSomali(wordStr);
        const entry = {
          id: id++,
          word: wordStr,
          norm,
          folded,
          rank: somaliRank(norm),
          posCode,
          partOfSpeech: mapPosGroup(posCode),
          category: expandGrammar(posCode),
          senseNumber: String(raw.n || '').trim(),
          inflections: String(raw.i || '').trim(),
          phonetic: `/${wordStr.toLowerCase().replace(/\s*\([^)]*\)/g, '').trim()}/`,
          definitionSo: defSo,
          defLower: defSo.toLowerCase(),
          exampleSo,
          synonyms,
          synLower: synonyms.join(', ').toLowerCase(),
          seeAlso,
          isCandidate: defs.length > 0 && defSo.length >= 24 && !defSo.startsWith('Eeg:') && !defSo.startsWith('La mid ah:')
        };

        allWords.push(entry);
        wordById.set(entry.id, entry);
        if (norm && !wordsByNorm.has(norm)) wordsByNorm.set(norm, entry);
        if (folded && !wordsByFolded.has(folded)) wordsByFolded.set(folded, entry);
        if (entry.isCandidate) {
          wotdCandidates.push(entry);
          if (norm.length === 5 && /^[a-z]+$/.test(norm)) {
            fiveLetterCandidates.push(entry);
          }
        }
      }

      allWords.sort((a, b) => a.rank - b.rank || a.norm.localeCompare(b.norm));
      const fmtCount = `${allWords.length.toLocaleString('en-US')} erey`;
      $('totalCountBadge').textContent = fmtCount;
      $('ciyaarCountBadge').textContent = fmtCount;
      $('loadingBanner').classList.add('hidden');

      pickWordOfDay();
      applySearchAndRender();
      loadEreyLe('daily');
      loadQuiz('daily');
    } catch (err) {
      $('loadingStatus').textContent = 'Khalad: fadlan ku fur faylasha server maxalli ah (e.g. npx serve webapp).';
      console.error(err);
    }
  }

  function wireEvents() {
    for (const btn of document.querySelectorAll('.nav-item')) {
      btn.addEventListener('click', () => switchTab(btn.dataset.tab));
    }

    let searchTimer = null;
    $('searchInput').addEventListener('input', (ev) => {
      searchQuery = ev.target.value;
      visibleLimit = PAGE_SIZE;
      $('clearSearchBtn').classList.toggle('hidden', !searchQuery);
      clearTimeout(searchTimer);
      searchTimer = setTimeout(applySearchAndRender, 120);
    });
    $('searchInput').addEventListener('keydown', (ev) => {
      if (ev.key === 'Enter') {
        recordSearch(searchQuery);
        applySearchAndRender();
      }
    });
    $('clearSearchBtn').addEventListener('click', () => {
      searchQuery = '';
      visibleLimit = PAGE_SIZE;
      $('searchInput').value = '';
      $('clearSearchBtn').classList.add('hidden');
      applySearchAndRender();
    });

    $('loadMoreBtn').addEventListener('click', () => {
      visibleLimit += PAGE_SIZE;
      renderWordList();
    });

    $('clearHistoryBtn').addEventListener('click', () => {
      store.wordHistory = [];
      store.searchHistory = [];
      saveStore();
      renderHistory();
      showToast('Taariikhda waa la tirtiray');
    });

    $('fontScaleSlider').addEventListener('input', (ev) => {
      store.fontScale = parseFloat(ev.target.value);
      saveStore();
      applyThemeAndScale();
    });
    for (const btn of $('fontPresetRow').querySelectorAll('button')) {
      btn.addEventListener('click', () => {
        store.fontScale = parseFloat(btn.dataset.scale);
        saveStore();
        applyThemeAndScale();
      });
    }
    for (const btn of $('themeRow').querySelectorAll('button')) {
      btn.addEventListener('click', () => {
        store.theme = btn.dataset.themeChoice;
        saveStore();
        applyThemeAndScale();
      });
    }

    for (const btn of $('gameTypeRow').querySelectorAll('button')) {
      btn.addEventListener('click', () => {
        activeGame = btn.dataset.game;
        for (const b of $('gameTypeRow').querySelectorAll('button')) {
          b.classList.toggle('active', b.dataset.game === activeGame);
        }
        $('ereyleContainer').classList.toggle('hidden', activeGame !== 'ereyle');
        $('qeexiddaContainer').classList.toggle('hidden', activeGame !== 'qeexidda');
        $('ciyaarSubtitle').textContent = activeGame === 'ereyle'
          ? 'EreyLe Halxidhaale • Wordle Af-Soomaali'
          : 'Qeexidda saxda ah • Offline Quiz';
        if (activeGame === 'ereyle') renderEreyLe();
        else renderQuiz();
      });
    }

    $('detailBackBtn').addEventListener('click', () => {
      detailStack.pop();
      if (!detailStack.length) $('detailOverlay').classList.add('hidden');
      else renderDetailSheet();
    });
    $('detailOverlay').addEventListener('click', (ev) => {
      if (ev.target === $('detailOverlay')) {
        detailStack = [];
        $('detailOverlay').classList.add('hidden');
      }
    });

    $('openSuggestFromSettings').addEventListener('click', () => openSuggestModal('', 'Talo / Erey Cusub'));
    $('closeSuggestBtn').addEventListener('click', () => $('suggestOverlay').classList.add('hidden'));
    $('suggestOverlay').addEventListener('click', (ev) => {
      if (ev.target === $('suggestOverlay')) $('suggestOverlay').classList.add('hidden');
    });
    for (const btn of $('suggestTypeChips').querySelectorAll('button')) {
      btn.addEventListener('click', () => {
        suggestType = btn.dataset.type;
        for (const b of $('suggestTypeChips').querySelectorAll('button')) {
          b.classList.toggle('active', b.dataset.type === suggestType);
        }
      });
    }
    $('suggestForm').addEventListener('submit', (ev) => {
      ev.preventDefault();
      const word = $('suggestWordInput').value.trim();
      const details = $('suggestDetailsInput').value.trim();
      if (!word || !details) return;
      store.suggestions.unshift({ id: Date.now(), word, type: suggestType, details });
      saveStore();
      $('suggestOverlay').classList.add('hidden');
      renderSuggestionsQueue();
      showToast('Waxaa lagu kaydiyay liiska offline-ka');
    });
    $('shareSuggestBtn').addEventListener('click', () => {
      const word = $('suggestWordInput').value.trim();
      const details = $('suggestDetailsInput').value.trim();
      if (!word || !details) return;
      const body = `Qaamuus Af-Soomaali\nNooca: ${suggestType}\nEreyga: ${word}\n\n${details}`;
      store.suggestions.unshift({ id: Date.now(), word, type: suggestType, details });
      saveStore();
      if (navigator.share) navigator.share({ title: `Qaamuus: ${word}`, text: body }).catch(() => copyText(body, 'La koobiyeeyay'));
      else copyText(body, 'Waa la koobiyeeyay si aad u dirto');
      $('suggestOverlay').classList.add('hidden');
      renderSuggestionsQueue();
    });

    // Physical keyboard support for EreyLe Halxidhaale on desktop
    window.addEventListener('keydown', (ev) => {
      if (currentTab !== 'ciyaar' || activeGame !== 'ereyle' || ereyleState.finished) return;
      if (!$('detailOverlay').classList.contains('hidden') || !$('suggestOverlay').classList.contains('hidden')) return;
      if (ev.ctrlKey || ev.metaKey || ev.altKey) return;
      if (ev.key === 'Enter') {
        ev.preventDefault();
        submitEreyLe();
      } else if (ev.key === 'Backspace') {
        ev.preventDefault();
        if (ereyleState.input.length) {
          ereyleState.input = ereyleState.input.slice(0, -1);
          renderEreyLe();
        }
      } else if (/^[a-zA-Z]$/.test(ev.key)) {
        const up = ev.key.toUpperCase();
        if (['P', 'V', 'Z'].includes(up)) return;
        if (ereyleState.input.length < 5) {
          ereyleState.input += up;
          ereyleState.feedback = '';
          renderEreyLe();
        }
      }
    });

    if ('serviceWorker' in navigator && location.protocol.startsWith('http')) {
      navigator.serviceWorker.register('./sw.js').catch(() => {});
    }
  }

  applyThemeAndScale();
  renderFilters();
  wireEvents();
  initData();
})();
