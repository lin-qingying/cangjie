'use client'

import { useEffect } from 'react'
import Link from 'next/link'

const basePath = process.env.NEXT_PUBLIC_BASE_PATH || ''

export default function RootRedirectPage() {
  useEffect(() => {
    window.location.replace(`${basePath}/zh`)
  }, [])

  return (
    <main className="flex min-h-screen items-center justify-center p-6 text-sm text-fd-muted-foreground">
      <Link href="/zh" className="underline">
        正在跳转到中文文档首页…
      </Link>
    </main>
  )
}
