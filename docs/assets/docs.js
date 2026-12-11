(() => {
  const dialog = document.querySelector('.search-dialog');
  const openButton = document.querySelector('[data-search-open]');
  const input = document.querySelector('#site-search');
  const status = document.querySelector('.search-status');
  const results = document.querySelector('.search-results');
  const directory = document.querySelector('.directory');
  const article = document.querySelector('.markdown-body');
  const base = document.body.dataset.baseurl || '';
  let indexRequest;
  let searchVersion = 0;

  function renderResults(index) {
    const terms = input.value.trim().toLowerCase().split(/\s+/).filter(Boolean);
    results.replaceChildren();
    if (!terms.length) {
      status.textContent = '按文档标题或路径查找';
      return;
    }
    const matches = index.filter(({title, path}) => {
      const text = (title + ' ' + path).toLowerCase();
      return terms.every(term => text.includes(term));
    });
    status.textContent = matches.length
      ? '找到 ' + matches.length + ' 篇文档' + (matches.length > 20 ? '，显示前 20 篇' : '')
      : '没有找到匹配的文档';
    for (const {title, path, url} of matches.slice(0, 20)) {
      const link = document.createElement('a');
      const detail = document.createElement('small');
      const item = document.createElement('li');
      link.href = url;
      link.textContent = title;
      detail.textContent = path;
      link.append(detail);
      item.append(link);
      results.append(item);
    }
  }

  async function search() {
    const version = ++searchVersion;
    if (!input.value.trim()) {
      renderResults([]);
      return;
    }
    status.textContent = '正在搜索…';
    indexRequest ??= fetch(base + '/search-index.json').then(response => {
      if (!response.ok) throw new Error('Search index unavailable');
      return response.json();
    }).catch(error => {
      indexRequest = undefined;
      throw error;
    });
    try {
      const index = await indexRequest;
      if (version === searchVersion) renderResults(index);
    } catch {
      if (version !== searchVersion) return;
      results.replaceChildren();
      status.textContent = '搜索暂时不可用，请重试或从文档目录浏览。';
    }
  }

  function openSearch() {
    dialog.showModal();
    input.focus();
    input.select();
    search();
  }

  if (dialog && typeof dialog.showModal === 'function') {
    openButton.hidden = false;
    openButton.addEventListener('click', openSearch);
    dialog.querySelector('[data-search-close]').addEventListener('click', () => dialog.close());
    input.addEventListener('input', search);
    dialog.addEventListener('keydown', event => {
      if (event.key === 'Enter' && event.target === input) {
        results.querySelector('a')?.click();
      }
      if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return;
      const links = Array.from(results.querySelectorAll('a'));
      const current = links.indexOf(document.activeElement);
      const next = event.key === 'ArrowDown' ? current + 1 : current - 1;
      if (!links.length || (current < 0 && event.key === 'ArrowUp')) return;
      event.preventDefault();
      (links[next] || (next < 0 ? input : links[current]))?.focus();
    });
    document.addEventListener('keydown', event => {
      if (event.key !== '/' || event.altKey || event.ctrlKey || event.metaKey || dialog.open) return;
      if (event.target instanceof Element && event.target.closest('input, textarea, select, [contenteditable]')) return;
      event.preventDefault();
      openSearch();
    });
  }

  if (directory && matchMedia('(max-width: 650px)').matches) directory.open = false;

  if (article) {
    const outline = document.querySelector('.page-outline');
    const list = outline.querySelector('ul');
    for (const heading of article.querySelectorAll('h2[id], h3[id]')) {
      const item = document.createElement('li');
      const link = document.createElement('a');
      link.classList.toggle('subheading', heading.tagName === 'H3');
      link.href = '#' + encodeURIComponent(heading.id);
      link.textContent = heading.textContent.trim();
      item.append(link);
      list.append(item);
    }
    outline.hidden = !list.children.length;

    // Links leaving docs/ still refer to source files in the repository.
    const sourcePath = article.closest('[data-source-path]').dataset.sourcePath;
    const root = 'https://github.com/lin-qingying/cangjie/blob/main/';
    const source = new URL('docs/' + sourcePath.split('/').map(encodeURIComponent).join('/'), root);
    for (const link of article.querySelectorAll('a[href^="../"]')) {
      const target = new URL(link.getAttribute('href'), source);
      if (target.href.startsWith(root) && !target.href.startsWith(root + 'docs/')) {
        link.href = target.href;
      }
    }
  }
})();
