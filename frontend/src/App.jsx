import { lazy, Suspense, useState } from 'react'
import { Activity, CalendarDays, ChartNoAxesCombined, LayoutDashboard, RefreshCw, ShieldCheck } from 'lucide-react'
import { defaults, useDashboard } from './useDashboard'
import { Filters, Kpis } from './components/Summary'
import Performance from './components/Performance'
import { DegradationLinks, Insights, Quality } from './components/Findings'
import { dateLabel } from './format'

const Analytics = lazy(() => import('./components/Analytics'))

export default function App() {
  const [filters, setFilters] = useState(defaults)
  const { data, refreshed, catalog, invalid, error, refresh } = useDashboard(filters)
  const clear = () => setFilters(defaults)
  const start = filters.from || catalog?.from, end = filters.to || catalog?.to
  return <><header className="top"><div className="wrap top-inner"><a className="brand" href="#overview"><span className="brand-mark"><Activity size={22}/></span>ServicePulse</a>
    <nav aria-label="Dashboard sections"><a href="#overview"><LayoutDashboard/>Overview</a><a href="#performance"><ChartNoAxesCombined/>Performance</a><a href="#quality"><ShieldCheck/>Data quality</a></nav>
    <button className="refresh" onClick={refresh}><RefreshCw size={14}/> Refresh data</button></div></header>
    <main className="wrap" id="overview"><div className="page-head"><h1>Service operations</h1>
      <div className="period"><span><CalendarDays size={15}/>{start && end ? dateLabel(start) + ' – ' + dateLabel(end,true) : 'All available dates'}</span>
      <small>{refreshed ? 'Last refreshed ' + refreshed.toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'}) : 'Awaiting refresh'}</small></div></div>
    {data && !invalid && <DegradationLinks insights={data.insights}/>}
    {catalog && <Filters value={filters} onChange={setFilters} clear={clear} catalog={catalog}/>}
    {invalid ? <div role="alert" className="panel state">Choose an end date on or after the start date.</div>
      : error ? <div role="alert" className="panel state"><h2>Dashboard unavailable</h2><p>Could not load the Spring Boot API. {error}</p><button onClick={refresh}>Retry</button></div>
      : !data ? <div role="status" className="panel state">Loading service usage…</div>
      : <>{data.filteredRecords.length ? <><Kpis data={data}/><Suspense fallback={<div className="panel state" role="status">Loading charts…</div>}><Analytics data={data}/></Suspense><Performance data={data}/><div className="findings-grid"><Insights data={data}/><Quality warnings={data.dataQualityWarnings}/></div></>
      : <><div className="panel state"><h2>No matching observations</h2><p>Adjust the service, dates or search to see usage.</p><button onClick={clear}>Clear filters</button></div><Quality warnings={data.dataQualityWarnings}/></>}</>}
    </main></>
}
