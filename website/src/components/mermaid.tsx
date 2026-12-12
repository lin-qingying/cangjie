'use client'

import { useEffect, useId, useState } from 'react'

export function Mermaid({ chart }: { chart: string }) {
  const id = useId().replace(/:/g, '')
  const [svg, setSvg] = useState('')

  useEffect(() => {
    let cancelled = false
    async function render() {
      const { default: mermaid } = await import('mermaid')
      const isDark = document.documentElement.classList.contains('dark')
      mermaid.initialize({
        startOnLoad: false,
        theme: isDark ? 'dark' : 'default',
        securityLevel: 'loose',
      })
      const { svg: rendered } = await mermaid.render(`mermaid-${id}-${Date.now()}`, chart)
      if (!cancelled) setSvg(rendered)
    }
    render()

    const observer = new MutationObserver(() => render())
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['class'] })
    return () => {
      cancelled = true
      observer.disconnect()
    }
  }, [chart, id])

  if (!svg) {
    return (
      <div className="my-6 rounded-lg border border-fd-border bg-fd-secondary/40 p-4 text-center text-xs text-fd-muted-foreground">
        正在渲染流程图…
      </div>
    )
  }

  return (
    <div
      className="my-6 flex justify-center overflow-x-auto rounded-lg border border-fd-border bg-fd-card p-4"
      dangerouslySetInnerHTML={{ __html: svg }}
    />
  )
}
