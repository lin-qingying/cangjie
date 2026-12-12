import { source } from '@/lib/source'
import { DocsPage, DocsBody, DocsDescription, DocsTitle } from 'fumadocs-ui/page'
import { Cards, Card } from 'fumadocs-ui/components/card'
import { notFound } from 'next/navigation'
import defaultMdxComponents from 'fumadocs-ui/mdx'
import { Mermaid } from '@/components/mermaid'
import type { PageTree } from 'fumadocs-core/server'

function findFolderByIndexUrl(
  nodes: PageTree.Node[],
  url: string
): PageTree.Folder | null {
  for (const node of nodes) {
    if (node.type === 'folder') {
      if (node.index?.url === url) return node
      const found = findFolderByIndexUrl(node.children, url)
      if (found) return found
    }
  }
  return null
}

function firstUrlOfNode(node: PageTree.Node): string | undefined {
  if (node.type === 'page') return node.url
  if (node.type === 'folder') {
    if (node.index) return node.index.url
    for (const child of node.children) {
      const u = firstUrlOfNode(child)
      if (u) return u
    }
  }
  return undefined
}

export default async function Page(props: {
  params: Promise<{ lang: string; slug?: string[] }>
}) {
  const { lang, slug } = await props.params
  const page = source.getPage(slug, lang)
  if (!page) notFound()

  const MDX = page.data.body
  const tree = source.pageTree[lang] ?? source.pageTree.zh
  const folder = findFolderByIndexUrl(tree.children, page.url)

  const childCards = folder
    ? folder.children
        .map((child) => {
          if (child.type === 'separator') return null
          const href = firstUrlOfNode(child)
          if (!href || href === page.url) return null
          return {
            title: String(child.name),
            href,
            description: child.description ? String(child.description) : undefined,
          }
        })
        .filter((x): x is NonNullable<typeof x> => x !== null)
    : []

  return (
    <DocsPage toc={page.data.toc} full={page.data.full}>
      <DocsTitle>{page.data.title}</DocsTitle>
      <DocsDescription>{page.data.description}</DocsDescription>
      <DocsBody>
        <MDX components={{ ...defaultMdxComponents, Mermaid }} />
        {childCards.length > 0 && (
          <Cards className="mt-6">
            {childCards.map((item) => (
              <Card
                key={item.href}
                title={item.title}
                description={item.description}
                href={item.href}
              />
            ))}
          </Cards>
        )}
      </DocsBody>
    </DocsPage>
  )
}

export async function generateStaticParams() {
  return source.generateParams('slug', 'lang')
}
