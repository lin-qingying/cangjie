(() => {
  const search = document.getElementById('doc-search');
  const links = Array.from(document.querySelectorAll('[data-doc-link]'));
  const count = document.getElementById('search-count');
  const toggle = document.getElementById('sidebar-toggle');
  const sidebar = document.getElementById('docs-sidebar');

  if (search) {
    search.addEventListener('input', () => {
      const query = search.value.trim().toLocaleLowerCase();
      let visible = 0;
      links.forEach((link) => {
        const haystack = (link.dataset.title + ' ' + link.dataset.path).toLocaleLowerCase();
        const match = !query || haystack.includes(query);
        link.hidden = !match;
        if (match) visible += 1;
      });
      if (count) count.textContent = query ? ('找到 ' + visible + ' 篇文档') : ('共 ' + links.length + ' 篇 Markdown 文档');
    });
  }

  if (toggle && sidebar) {
    toggle.addEventListener('click', () => {
      const open = sidebar.classList.toggle('open');
      toggle.setAttribute('aria-expanded', String(open));
    });
    sidebar.querySelectorAll('a').forEach((link) => {
      link.addEventListener('click', () => {
        sidebar.classList.remove('open');
        toggle.setAttribute('aria-expanded', 'false');
      });
    });
  }
})();
