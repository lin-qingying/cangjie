import fs from 'node:fs'
import path from 'node:path'
import { defineDocs, defineConfig } from 'fumadocs-mdx/config'

const GITHUB_REPO = 'https://github.com/lin-qingying/cangjie'
const BASE_PATH = process.env.GITHUB_ACTIONS ? '/cangjie' : ''
const repoRoot = fs.existsSync(path.resolve(process.cwd(), '../docs'))
  ? path.resolve(process.cwd(), '..')
  : process.cwd()
const docsRoot = path.resolve(repoRoot, 'docs')

const cangjieLanguage = {
  name: 'cj',
  displayName: 'Cangjie',
  scopeName: 'source.cj',
  aliases: ['cangjie'],
  patterns: [
    { include: '#comments' },
    { include: '#strings' },
    { include: '#numbers' },
    { include: '#annotations' },
    { include: '#keywords' },
    { include: '#builtins' },
    { include: '#types' },
    { include: '#operators' }
  ],
  repository: {
    comments: {
      patterns: [
        { name: 'comment.line.double-slash.cj', match: '//.*$' },
        { name: 'comment.block.cj', begin: '/\\*', end: '\\*/' }
      ]
    },
    strings: {
      patterns: [
        {
          name: 'string.quoted.double.cj',
          begin: '"',
          end: '"',
          patterns: [
            { name: 'constant.character.escape.cj', match: '\\\\([btnfr"\'\\\\]|u\\{[0-9A-Fa-f]+\\})' },
            { name: 'variable.other.interpolation.cj', begin: '\\$\\{', end: '\\}', patterns: [{ include: '#keywords' }, { include: '#types' }, { include: '#numbers' }] }
          ]
        },
        {
          name: 'string.quoted.single.cj',
          begin: "'",
          end: "'",
          patterns: [
            { name: 'constant.character.escape.cj', match: '\\\\([btnfr"\'\\\\]|u\\{[0-9A-Fa-f]+\\})' },
            { name: 'variable.other.interpolation.cj', begin: '\\$\\{', end: '\\}', patterns: [{ include: '#keywords' }, { include: '#types' }, { include: '#numbers' }] }
          ]
        }
      ]
    },
    numbers: {
      patterns: [
        { name: 'constant.numeric.cj', match: '\\b(0[xX][0-9A-Fa-f_]+|0[bB][01_]+|[0-9][0-9_]*(\\.[0-9][0-9_]*)?([eE][+-]?[0-9][0-9_]*)?(f16|f32|f64|i8|i16|i32|i64|u8|u16|u32|u64)?|[0-9][0-9_]*(i8|i16|i32|i64|u8|u16|u32|u64))\\b' }
      ]
    },
    annotations: {
      patterns: [
        { name: 'entity.name.function.macro.cj', match: '@[A-Za-z_][A-Za-z0-9_]*' }
      ]
    },
    keywords: {
      patterns: [
        { name: 'keyword.control.cj', match: '\\b(as|break|case|catch|continue|do|else|finally|for|if|in|is|match|return|spawn|synchronized|throw|try|unsafe|where|while)\\b' },
        { name: 'keyword.declaration.cj', match: '\\b(class|const|enum|extend|foreign|func|import|init|interface|let|macro|main|mut|open|operator|override|package|private|protected|public|internal|static|struct|var)\\b' },
        { name: 'variable.language.cj', match: '\\b(this|super)\\b' }
      ]
    },
    builtins: {
      patterns: [
        { name: 'constant.language.cj', match: '\\b(true|false|None|Some)\\b' },
        { name: 'support.function.cj', match: '\\b(print|println)\\b' }
      ]
    },
    types: {
      patterns: [
        { name: 'support.type.cj', match: '\\b(Bool|Int8|Int16|Int32|Int64|IntNative|UInt8|UInt16|UInt32|UInt64|UIntNative|Float16|Float32|Float64|Rune|String|Unit|Nothing|Option|Array|Range|ArrayList|HashSet|HashMap|Exception|Error|Future|Thread|Mutex|Tokens|Token|CType|CPointer|CString)\\b' }
      ]
    },
    operators: {
      patterns: [
        { name: 'keyword.operator.cj', match: '(=>|\\?\\?|\\.\\.=|\\.\\.|==|!=|<=|>=|&&|\\|\\||\\+\\+|--|\\*\\*|[+\\-*/%<>=!&|?:])' }
      ]
    }
  }
}

function buildDocIndex(): { slugSet: Set<string>; stemToSlug: Map<string, string> } {
  const slugSet = new Set<string>()
  const stemToSlug = new Map<string, string>()

  const walk = (dir: string, relDir = '') => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      if (entry.name.startsWith('.')) continue
      const full = path.join(dir, entry.name)
      const rel = relDir ? `${relDir}/${entry.name}` : entry.name
      if (entry.isDirectory()) {
        if (entry.name === 'internal' || entry.name === 'plans' || entry.name === 'node_modules') continue
        walk(full, rel)
      } else if (entry.isFile() && entry.name.endsWith('.md')) {
        if (/^README/i.test(entry.name)) continue
        const cleanSlug = rel
          .replace(/\.(en|zh-CN)\.md$/, '')
          .replace(/\.md$/, '')
          .replace(/\/index$/, '')
        slugSet.add(cleanSlug)
        const stem = path.posix.basename(cleanSlug)
        if (stem && stem !== 'index' && !stemToSlug.has(stem)) {
          stemToSlug.set(stem, cleanSlug)
        }
      }
    }
  }
  walk(docsRoot)
  return { slugSet, stemToSlug }
}

const docIndex = buildDocIndex()

function extractPlainText(node: any): string {
  if (!node) return ''
  if (typeof node.value === 'string') return node.value
  if (Array.isArray(node.children)) return node.children.map(extractPlainText).join('')
  return ''
}

function remarkMermaid() {
  return (tree: any) => {
    const visit = (node: any) => {
      if (node?.type === 'code' && node.lang === 'mermaid') {
        node.type = 'mermaid'
        node.data = {
          hName: 'Mermaid',
          hProperties: { chart: node.value },
        }
        return
      }
      if (Array.isArray(node?.children)) {
        for (const child of node.children) visit(child)
      }
    }
    visit(tree)
  }
}

function remarkRewriteLinks() {
  return (tree: any, vfile: any) => {
    const filePath: string = vfile?.path || ''
    const fileDir = filePath ? path.dirname(filePath) : docsRoot
    const currentLocale = filePath.endsWith('.en.md') ? 'en' : 'zh'

    const toDocUrl = (slug: string, locale: string, hash: string) =>
      `${BASE_PATH}/${locale}/docs/${slug}${hash}`

    const toGithubUrl = (absPath: string, hash: string) => {
      const rel = path.relative(repoRoot, absPath).replace(/\\/g, '/')
      if (rel.startsWith('..')) return null
      const kind = fs.existsSync(absPath) && fs.statSync(absPath).isDirectory() ? 'tree' : 'blob'
      return `${GITHUB_REPO}/${kind}/main/${rel}${hash}`
    }

    const rewriteHref = (href: string, linkText: string): string => {
      if (!href || /^(https?:|mailto:|tel:|#)/i.test(href)) return href
      const hashIdx = href.indexOf('#')
      const rawPath = hashIdx >= 0 ? href.slice(0, hashIdx) : href
      const hash = hashIdx >= 0 ? href.slice(hashIdx) : ''
      if (!rawPath) return href

      const lowerText = linkText.trim().toLowerCase()
      let targetLocale = currentLocale
      if (rawPath.endsWith('.zh-CN.md') || lowerText === '中文' || lowerText === '简体中文') {
        targetLocale = 'zh'
      } else if (rawPath.endsWith('.en.md') || lowerText === 'english') {
        targetLocale = 'en'
      }

      // 1. Try resolving directly relative to current file
      const directAbs = path.resolve(fileDir, rawPath)
      const relToDocs = path.relative(docsRoot, directAbs).replace(/\\/g, '/')
      if (
        rawPath.endsWith('.md') &&
        !relToDocs.startsWith('..') &&
        !relToDocs.startsWith('internal/') &&
        !relToDocs.startsWith('plans/') &&
        !/^README/i.test(path.posix.basename(relToDocs))
      ) {
        const cleanSlug = relToDocs
          .replace(/\.(en|zh-CN)\.md$/, '')
          .replace(/\.md$/, '')
          .replace(/\/index$/, '')
        if (docIndex.slugSet.has(cleanSlug)) {
          return toDocUrl(cleanSlug, targetLocale, hash)
        }
      }

      // 2. Try matching by basename (for docs moved into guide/tools/architecture/reference)
      if (rawPath.endsWith('.md') && !rawPath.startsWith('..')) {
        const stem = path.posix
          .basename(rawPath)
          .replace(/\.(en|zh-CN)\.md$/, '')
          .replace(/\.md$/, '')
        const matchedSlug = docIndex.stemToSlug.get(stem)
        if (matchedSlug) {
          return toDocUrl(matchedSlug, targetLocale, hash)
        }
      }

      // 3. Try resolving to a repository file (check both current dir and legacy docsRoot)
      for (const candidate of [directAbs, path.resolve(docsRoot, rawPath)]) {
        if (fs.existsSync(candidate)) {
          const gh = toGithubUrl(candidate, hash)
          if (gh) return gh
        }
      }

      return href
    }

    const visit = (node: any) => {
      if (node?.type === 'link' && typeof node.url === 'string') {
        node.url = rewriteHref(node.url, extractPlainText(node))
      }
      if (Array.isArray(node?.children)) {
        for (const child of node.children) visit(child)
      }
    }
    visit(tree)
  }
}

function rehypeStripLeadingH1() {
  return (tree: any) => {
    if (!Array.isArray(tree?.children)) return
    const idx = tree.children.findIndex(
      (node: any) => node?.type === 'element' && node.tagName === 'h1'
    )
    if (idx !== -1) {
      tree.children.splice(idx, 1)
    }
  }
}

export const docs = defineDocs({
  dir: '../docs',
  docs: {
    files: ['**/*.md', '!internal/**', '!plans/**', '!**/README*.md'],
  },
})

export default defineConfig({
  mdxOptions: {
    remarkPlugins: [remarkMermaid, remarkRewriteLinks],
    rehypePlugins: [rehypeStripLeadingH1],
    rehypeCodeOptions: {
      themes: {
        light: 'github-light',
        dark: 'github-dark',
      },
      langs: [cangjieLanguage as any],
      fallbackLanguage: 'text',
    },
  },
})
