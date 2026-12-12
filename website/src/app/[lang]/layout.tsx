import { RootProvider } from 'fumadocs-ui/provider'
import type { Translations } from 'fumadocs-ui/i18n'
import type { ReactNode } from 'react'
import { i18n } from '@/lib/i18n'
import { HtmlLang } from '@/components/html-lang'

const zhTranslations: Partial<Translations> = {
  search: '搜索文档',
  searchNoResult: '未找到相关文档',
  toc: '本页目录',
  tocNoHeadings: '无目录',
  lastUpdate: '最后更新',
  chooseLanguage: '切换语言',
  nextPage: '下一页',
  previousPage: '上一页',
  chooseTheme: '切换主题',
  editOnGithub: '在 GitHub 上编辑',
}

const locales = [
  { name: '简体中文', locale: 'zh' },
  { name: 'English', locale: 'en' },
]

const searchApi = `${process.env.NEXT_PUBLIC_BASE_PATH || ''}/api/search`

export function generateStaticParams() {
  return i18n.languages.map((lang) => ({ lang }))
}

export default async function LangLayout({
  params,
  children,
}: {
  params: Promise<{ lang: string }>
  children: ReactNode
}) {
  const { lang } = await params

  return (
    <RootProvider
      i18n={{
        locale: lang,
        locales,
        translations: lang === 'zh' ? zhTranslations : undefined,
      }}
      search={{
        options: {
          type: 'static',
          api: searchApi,
        },
      }}
    >
      <HtmlLang lang={lang} />
      {children}
    </RootProvider>
  )
}
