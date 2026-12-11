import React, { useEffect, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';

const base = document.body.dataset.baseurl || '';

function DocumentSearch() {
  const dialog = useRef(null);
  const input = useRef(null);
  const opener = useRef(null);
  const results = useRef(null);
  const [isOpen, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [index, setIndex] = useState(null);
  const [error, setError] = useState(false);

  function openSearch() {
    dialog.current.showModal();
    setOpen(true);
    input.current.focus();
    input.current.select();
  }

  useEffect(() => {
    function handleShortcut(event) {
      if (event.key !== '/' || event.altKey || event.ctrlKey || event.metaKey || dialog.current.open) return;
      if (event.target instanceof Element && event.target.closest('input, textarea, select, [contenteditable]')) return;
      event.preventDefault();
      openSearch();
    }

    document.addEventListener('keydown', handleShortcut);
    return () => document.removeEventListener('keydown', handleShortcut);
  }, []);

  useEffect(() => {
    if (!isOpen || index) return;
    const request = new AbortController();
    setError(false);

    async function loadIndex() {
      try {
        const response = await fetch(base + '/search-index.json', {
          signal: request.signal,
          cache: 'no-cache',
        });
        if (!response.ok) throw new Error('Search index unavailable');
        setIndex(await response.json());
      } catch {
        if (!request.signal.aborted) setError(true);
      }
    }

    loadIndex();
    return () => request.abort();
  }, [isOpen, index]);

  const terms = query.trim().toLowerCase().split(/\s+/).filter(Boolean);
  const matches = terms.length && index ? index.filter(({ aliases, title, path }) => {
    const text = [title, path, aliases].join(' ').toLowerCase();
    return terms.every(term => text.includes(term));
  }) : [];
  let message = '按文档标题或路径查找';
  if (error) message = '搜索暂时不可用，重新打开搜索可重试。';
  else if (!index) message = '正在加载文档索引…';
  else if (terms.length) {
    message = matches.length ? '找到 ' + matches.length + ' 篇文档' : '没有找到匹配的文档';
    if (matches.length > 20) message += '，显示前 20 篇';
  }

  function handleKeys(event) {
    const links = Array.from(results.current.querySelectorAll('a'));
    if (event.key === 'Enter' && event.target === input.current) {
      links[0]?.click();
      return;
    }
    if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return;
    if (!links.length) return;

    const current = links.indexOf(document.activeElement);
    if (current < 0 && event.key === 'ArrowUp') return;
    const next = current + (event.key === 'ArrowDown' ? 1 : -1);
    event.preventDefault();
    (next < 0 ? input.current : links[next] || links[current])?.focus();
  }

  return (
    <>
      <button type="button" className="search-open" ref={opener} onClick={openSearch} aria-haspopup="dialog">
        <span>搜索<span className="search-extra">文档</span></span><kbd aria-hidden="true">/</kbd>
      </button>
      <dialog className="search-dialog" ref={dialog} aria-labelledby="search-title" onKeyDown={handleKeys}
        onClose={() => { setOpen(false); opener.current.focus(); }}>
        <div className="search-head">
          <h2 id="search-title">搜索文档</h2>
          <button type="button" aria-label="关闭搜索" onClick={() => dialog.current.close()}>关闭</button>
        </div>
        <label className="sr-only" htmlFor="site-search">文档标题或路径</label>
        <input id="site-search" ref={input} type="search" placeholder="输入文档标题或路径"
          autoComplete="off" value={query} onChange={event => setQuery(event.target.value)} />
        <p className="search-status" aria-live="polite">{message}</p>
        <ol className="search-results" ref={results}>
          {matches.slice(0, 20).map(({ title, path, url }) => (
            <li key={path}><a href={url}>{title}<small>{path}</small></a></li>
          ))}
        </ol>
      </dialog>
    </>
  );
}

function PageOutline({ headings }) {
  return (
    <nav aria-label="本页目录">
      <h2>本页目录</h2>
      <ul>
        {headings.map(({ id, level, text }) => (
          <li key={id}><a className={level === 'H3' ? 'subheading' : undefined}
            href={'#' + encodeURIComponent(id)}>{text}</a></li>
        ))}
      </ul>
    </nav>
  );
}

const searchRoot = document.querySelector('#search-root');
if (searchRoot && typeof HTMLDialogElement.prototype.showModal === 'function') {
  createRoot(searchRoot).render(<DocumentSearch />);
}

const directory = document.querySelector('.directory');
if (directory && matchMedia('(max-width: 650px)').matches) directory.open = false;

const article = document.querySelector('.markdown-body');
const outline = document.querySelector('#outline-root');
if (article && outline) {
  const headings = Array.from(article.querySelectorAll('h2[id], h3[id]'), heading => ({
    id: heading.id,
    level: heading.tagName,
    text: heading.textContent.trim(),
  }));
  if (headings.length) {
    createRoot(outline).render(<PageOutline headings={headings} />);
    outline.hidden = false;
  }

  // Links leaving docs/ refer to source files in the repository.
  const sourcePath = article.closest('[data-source-path]').dataset.sourcePath;
  const root = 'https://github.com/lin-qingying/cangjie/blob/main/';
  const source = new URL('docs/' + sourcePath.split('/').map(encodeURIComponent).join('/'), root);
  for (const link of article.querySelectorAll('a[href^="../"]')) {
    const target = new URL(link.getAttribute('href'), source);
    if (target.href.startsWith(root) && !target.href.startsWith(root + 'docs/')) link.href = target.href;
  }
}
