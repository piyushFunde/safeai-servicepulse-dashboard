import { AlertTriangle, ArrowDownRight, ChevronDown, ShieldCheck, TrendingUp } from 'lucide-react'
import { dateLabel, ms, number, percent } from '../format'

export function DegradationLinks({ insights }) {
  return insights.map(({ service, firstWeek, lastWeek }) =>
    <a className="triage-link" key={service} href={'#' + encodeURIComponent('evidence-' + service)}>
      <strong><AlertTriangle size={16}/> {service} · Potential degradation</strong>
      <span>Mean p95 <b>{ms(firstWeek.averageDailyP95Ms)} → {ms(lastWeek.averageDailyP95Ms)}</b></span>
      <span>Error rate <b>{percent(firstWeek.errorRatePercent)} → {percent(lastWeek.errorRatePercent)}</b></span>
      <span className="evidence-link">View evidence <ArrowDownRight size={15}/></span>
    </a>)
}

export function Insights({ data }) {
  const count = data.insights.length + data.usageInsights.length
  return <section className="panel findings"><div className="section-head"><h2><TrendingUp size={18}/> Actionable insights</h2><span>{count} detected</span></div>
    {data.insights.map(i => <article className="alert" id={'evidence-' + i.service} tabIndex={-1} key={i.service}><AlertTriangle size={17}/><div><h3>{i.service} · Potential degradation</h3>
      <p>Average p95 rose from <b>{ms(i.firstWeek.averageDailyP95Ms)}</b> to <b>{ms(i.lastWeek.averageDailyP95Ms)}</b>. Error rate rose from <b>{percent(i.firstWeek.errorRatePercent)}</b> to <b>{percent(i.lastWeek.errorRatePercent)}</b>.</p>
      <small>{dateLabel(i.firstWeek.from)}–{dateLabel(i.firstWeek.to)} compared with {dateLabel(i.lastWeek.from)}–{dateLabel(i.lastWeek.to)}</small></div></article>)}
    {data.usageInsights.map(i => <article className="alert volume" key={i.service+'-volume'}><TrendingUp size={17}/><div><h3>{i.service} · Request volume shift</h3>
      <p>Weekly requests changed by {i.changePercent.toFixed(1)}%, from {number(i.firstWeekRequests)} to {number(i.lastWeekRequests)}.</p>
      <small>Weeks starting {dateLabel(i.firstFrom)} and {dateLabel(i.lastFrom)}</small></div></article>)}
    {!count && <p className="inset">No alerts for this selection. Comparisons require two complete weeks of observations.</p>}
  </section>
}

const groups = [
  ['EXACT_DUPLICATE','Duplicate records removed'], ['INVALID_LATENCY','Missing or invalid latency'],
  ['NEGATIVE_COST','Invalid costs excluded'], ['AMBIGUOUS_SERVICE','Ambiguous service assignments'],
  ['MISSING_SERVICE_DATE','Missing service/date records']
]
export function Quality({ warnings }) {
  return <section id="quality" className="panel findings"><div className="section-head"><h2><ShieldCheck size={18}/> Data quality</h2><span>{warnings.length} findings</span></div>
    {groups.map(([code,label]) => {
      const issues = warnings.filter(w=>w.code === code)
      return <details className="quality-row" key={code}><summary>{label}<span className="count">{issues.length}</span><ChevronDown size={14}/></summary>
        {issues.length ? issues.map((w,index)=><p key={index}><b>{w.date} · {w.service}</b><br/>{w.message} {w.sourceRows.length > 0 && 'Source rows: ' + w.sourceRows.join(', ')} {code === 'AMBIGUOUS_SERVICE' && 'Included in system totals under unclassified.'}</p>) : <p>No matching findings.</p>}
      </details>
    })}
  </section>
}
