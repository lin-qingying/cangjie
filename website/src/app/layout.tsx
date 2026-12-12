import './global.css'
import type { ReactNode } from 'react'

export const metadata = {
  title: 'Cangjie Docs',
  description: 'Cangjie compiler frontend, CFIR semantic analysis, and IDE toolchain documentation',
}

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="zh-CN" suppressHydrationWarning>
      <body className="flex flex-col min-h-screen">{children}</body>
    </html>
  )
}
