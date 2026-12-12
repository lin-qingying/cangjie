import { HomeLayout } from 'fumadocs-ui/layouts/home'
import Link from 'next/link'
import { ArrowRight, FolderOpen, FileText } from 'lucide-react'
import { baseOptions } from '@/app/layout.config'
import { source } from '@/lib/source'
import type { PageTree } from 'fumadocs-core/server'

function findFirstLink(node: PageTree.Node): string | undefined {
  if (node.type === 'page') return node.url
  if (node.type === 'folder') {
    if (node.index) return node.index.url
    for (const child of node.children) {
      const url = findFirstLink(child)
      if (url) return url
    }
  }
  return undefined
}

function countPages(node: PageTree.Node): number {
  if (node.type === 'page') return 1
  if (node.type === 'folder') {
    return (node.index ? 1 : 0) + node.children.reduce((sum, c) => sum + countPages(c), 0)
  }
  return 0
}

export function HomeContent({ lang }: { lang: string }) {
  const isEn = lang === 'en'
  const tree = source.pageTree[lang] ?? source.pageTree.zh
  const sections = tree.children
    .map((node) => {
      const url = findFirstLink(node)
      if (!url) return null
      return {
        title: String(node.name),
        url,
        isFolder: node.type === 'folder',
        count: countPages(node),
      }
    })
    .filter((x): x is NonNullable<typeof x> => x !== null)

  const entryUrl = sections[0]?.url ?? `/${lang}/docs`

  return (
    <HomeLayout {...baseOptions(lang)}>
      <main className="mx-auto flex w-full max-w-6xl flex-1 flex-col px-6 py-20 md:py-28">
        <section className="flex flex-col items-center text-center">
          <h1 className="max-w-3xl bg-gradient-to-b from-fd-foreground to-fd-foreground/70 bg-clip-text text-4xl font-bold tracking-tight text-transparent sm:text-6xl">
            Cangjie Docs
          </h1>
          <p className="mt-5 max-w-xl text-base leading-relaxed text-fd-muted-foreground sm:text-lg">
            {isEn
              ? 'Documentation site automatically generated from repository Markdown files, with full-text search and bilingual navigation.'
              : '自动扫描仓库文档生成的现代化文档站，支持全文检索、中英切换与深浅色主题。'}
          </p>
          <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
            <Link
              href={entryUrl}
              className="inline-flex items-center gap-2 rounded-lg bg-fd-primary px-5 py-2.5 text-sm font-medium text-fd-primary-foreground shadow-sm transition hover:opacity-90"
            >
              {isEn ? 'Browse Docs' : '进入文档'}
              <ArrowRight className="size-4" />
            </Link>
          </div>
        </section>

        <section className="mt-16 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {sections.map((section) => (
            <Link
              key={section.url}
              href={section.url}
              className="group rounded-xl border border-fd-border bg-fd-card p-6 transition hover:border-fd-primary/50 hover:bg-fd-accent/40"
            >
              <div className="flex items-center justify-between">
                {section.isFolder ? (
                  <FolderOpen className="size-5 text-fd-primary" />
                ) : (
                  <FileText className="size-5 text-fd-primary" />
                )}
                <span className="text-xs text-fd-muted-foreground">
                  {isEn ? `${section.count} docs` : `${section.count} 篇`}
                </span>
              </div>
              <h2 className="mt-4 text-base font-semibold text-fd-foreground group-hover:text-fd-primary">
                {section.title}
              </h2>
            </Link>
          ))}
        </section>
      </main>
    </HomeLayout>
  )
}
