import { HomeContent } from '@/components/home-content'

export default async function LangHomePage({
  params,
}: {
  params: Promise<{ lang: string }>
}) {
  const { lang } = await params
  return <HomeContent lang={lang} />
}
