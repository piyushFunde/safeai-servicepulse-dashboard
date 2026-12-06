import { Activity, CircleDollarSign, Layers3, Search, SlidersHorizontal, RotateCcw } from 'lucide-react'
import { money, number, percent } from '../format'

export function Filters({ value, onChange, clear, catalog }) {
  const field = name => ({ value: value[name], onChange: e => onChange({ ...value, [name]: e.target.value }) })
  return <section className="filters panel" aria-label="Dashboard filters">
    <div className="filter-label"><SlidersHorizontal size={16}/><div>Filters
      {!value.from && !value.to && <small>All available dates</small>}</div></div>
    <label>Service<select aria-label="Service" {...field('service')}><option value="">All services</option>{catalog?.services.map(s => <option key={s}>{s}</option>)}</select></label>
    <label>Start date<input type="date" {...field('from')} /></label>
    <label>End date<input type="date" {...field('to')} /></label>
    <label className="search-label">Search<div className="input-icon"><Search size={14}/><input type="search" placeholder="Service or region…" {...field('search')} /></div></label>
    <button className="clear" onClick={clear}><RotateCcw size={13}/> Clear filters</button>
  </section>
}

export function Kpis({ data }) {
  const t = data.totals
  const items = [
    [Layers3, 'Total requests', number(t.totalRequests), number(t.recordCount) + ' daily observations'],
    [Activity, 'Error rate', percent(t.errorRatePercent), number(t.totalErrors) + ' total errors'],
    [CircleDollarSign, 'Total cost (USD)', money(t.validCostCount ? t.totalValidCostUsd : null), number(t.validCostCount) + ' valid cost observations']
  ]
  return <div className="kpis">{items.map(([Icon, title, value, detail]) =>
    <article className="panel kpi" key={title}><span className="iconbox"><Icon size={16}/></span>
      <h2>{title}</h2><strong>{value}</strong><small>{detail}</small></article>)}</div>
}
