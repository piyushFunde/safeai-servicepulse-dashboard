import { useEffect, useState } from 'react'

export const defaults = { service: '', from: '', to: '', search: '' }

export function useDashboard(filters) {
  const [version, setVersion] = useState(0)
  const [result, setResult] = useState(null)
  const [catalog, setCatalog] = useState(null)
  const params = new URLSearchParams(Object.entries(filters).filter(([,v]) => v.trim() !== '')).toString()
  const key = version + ':' + params
  const invalid = filters.from && filters.to && filters.from > filters.to

  useEffect(() => {
    if (invalid) return
    const controller = new AbortController()
    const timer = setTimeout(async () => {
      try {
        const response = await fetch('/api/dashboard?' + params, { signal: controller.signal })
        if (!response.ok) throw new Error('API returned HTTP ' + response.status)
        const data = await response.json()
        if (controller.signal.aborted) return
        if (!params) setCatalog({ services: data.serviceBreakdown.map(s => s.service),
          from: data.dailyUsageTrends.at(0)?.date, to: data.dailyUsageTrends.at(-1)?.date })
        setResult({ key, data, refreshed: new Date() })
      } catch (error) {
        if (!controller.signal.aborted) setResult({ key, error: error.message })
      }
    }, params ? 180 : 0)
    return () => { clearTimeout(timer); controller.abort() }
  }, [params, key, invalid])

  return { ...(result?.key === key ? result : {}), catalog, invalid,
    refresh: () => setVersion(n => n + 1) }
}
