import { useState } from 'react'
import { ArrowDown, ArrowUp, ArrowUpDown, Server } from 'lucide-react'
import { money, ms, number, percent } from '../format'

export default function Performance({ data }) {
  const [sort, setSort] = useState({ key: 'totalRequests', direction: -1 })
  const regions = new Map()
  for (const r of data.filteredRecords) {
    if (!regions.has(r.service)) regions.set(r.service, new Set())
    regions.get(r.service).add(r.original.region)
  }
  const degrading = new Set(data.insights.map(i => i.service))
  const volumeShifts = new Set(data.usageInsights.map(i => i.service))
  const rows = [...data.serviceBreakdown].sort((a,b) => {
    const x = a.metrics[sort.key], y = b.metrics[sort.key]
    if (x == null || y == null) return Number(x == null) - Number(y == null)
    return (x-y)*sort.direction || a.service.localeCompare(b.service)
  })
  function column(title, key) {
    const active = sort.key === key
    const Icon = active ? sort.direction === -1 ? ArrowDown : ArrowUp : ArrowUpDown
    return <th aria-sort={active ? sort.direction === -1 ? 'descending' : 'ascending' : 'none'}><button onClick={() => setSort({key,direction:active ? -sort.direction : -1})}>{title}<Icon size={12}/></button></th>
  }
  return <section id="performance" className="panel performance"><div className="section-head"><h2>Service performance</h2><span>{rows.length} services</span></div>
    <div className="table-scroll" tabIndex="0" role="region" aria-label="Service performance table"><table><thead><tr><th>Service</th>{column('Error rate','errorRatePercent')}{column('Avg p95','averageDailyP95Ms')}{column('Total requests','totalRequests')}<th className="region">Region</th><th>Total cost</th><th className="health-column">Health status</th></tr></thead>
    <tbody>{rows.map(({service,metrics:m}) => {
      const status = service === 'unclassified' ? 'Unclassified' : degrading.has(service) ? 'Review' : volumeShifts.has(service) ? 'Volume shift' : 'No alert'
      const badge = <span className={'status ' + (degrading.has(service) ? 'amber' : 'neutral')}><i/>{status}</span>
      return <tr key={service}><td><span className="service-name"><Server size={14}/>{service}</span><span className="mobile-status">{badge}</span></td>
        <td>{percent(m.errorRatePercent)}</td><td>{ms(m.averageDailyP95Ms)}</td><td>{number(m.totalRequests)}</td><td className="region">{[...regions.get(service)].sort().join(', ')}</td><td>{money(m.validCostCount ? m.totalValidCostUsd : null)}</td>
        <td className="health-column">{badge}</td></tr>
    })}</tbody></table></div></section>
}
