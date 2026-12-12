import type { BaseLayoutProps } from 'fumadocs-ui/layouts/shared'
import type { PageTree } from 'fumadocs-core/server'
import { source } from '@/lib/source'

function findFirstLink(nodes: PageTree.Node[]): string | undefined {
  for (const node of nodes) {
    if (node.type === 'page') return node.url
    if (node.type === 'folder') {
      if (node.index) return node.index.url
      const nested = findFirstLink(node.children)
      if (nested) return nested
    }
  }
  return undefined
}

export function baseOptions(locale: string): BaseLayoutProps {
  const tree = source.pageTree[locale] ?? source.pageTree.zh
  const firstUrl = findFirstLink(tree.children)
  return {
    i18n: true,
    nav: {
      title: (
        <span className="inline-flex items-center gap-2 font-semibold tracking-tight">
          <span className="size-2 rounded-full bg-blue-600 dark:bg-blue-400" />
          Cangjie
        </span>
      ),
      url: `/${locale}`,
    },
    githubUrl: 'https://github.com/lin-qingying/cangjie',
    links: firstUrl
      ? [{ text: locale === 'en' ? 'Docs' : '文档', url: firstUrl }]
      : [],
  }
}
