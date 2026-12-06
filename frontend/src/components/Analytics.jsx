import { useState } from 'react'
import { Area, AreaChart, Bar, BarChart, CartesianGrid, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { dateLabel, short, ms, number } from '../format'

const blue = '#3467dc', teal = '#14867d'
const axis = { axisLine: false, tickLine: false, tick: { fill: '#5d6c82', fontSize: 11 } }

export default function Analytics({ data }) {
  const [metric, setMetric] = useState('requests')
  const latency = metric === 'latency'
  const color = latency ? teal : blue
  const dates = new Map(data.dailyUsageTrends.map(d => [d.date, d.metrics]))
  for (const w of data.dataQualityWarnings) if (w.code === 'MISSING_SERVICE_DATE' && !dates.has(w.date)) dates.set(w.date, null)
  const observedDates = [...dates.keys()].sort()
  const days = []
  const dayInMs = 86400000
  for (let time = Date.parse(observedDates[0]); time <= Date.parse(observedDates.at(-1)); time += dayInMs) {
    const date = new Date(time).toISOString().slice(0, 10)
    const metrics = dates.get(date)
    days.push({ date, value: latency ? metrics?.averageDailyP95Ms : metrics?.totalRequests })
  }
  const services = data.serviceBreakdown.map(s => ({ name: s.service, value: s.metrics.totalRequests })).sort((a,b) => b.value-a.value)
  return <section id="analytics" className="analytics">
    <article className="panel plot"><div className="plot-head"><div><h2>Usage analytics</h2><p>{latency ? 'Daily average of reported p95 latencies' : 'Daily request volume across selected services'}</p></div>
      <div className="tabs">{['requests','latency'].map(m => <button key={m} aria-pressed={metric === m} onClick={() => setMetric(m)}>{m}</button>)}</div></div>
      <div className="legend"><i style={{background:color}}/>{latency ? 'Average p95 (ms)' : 'Requests'}</div>
      <div className="chart"><ResponsiveContainer width="100%" height="100%"><AreaChart data={days} margin={{top:8,right:14,left:0,bottom:2}}>
        <defs><linearGradient id="area-fill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor={color} stopOpacity=".21"/><stop offset="100%" stopColor={color} stopOpacity=".02"/></linearGradient></defs>
        <CartesianGrid vertical={false} stroke="#e2e8ef" strokeDasharray="3 4"/><XAxis dataKey="date" {...axis} tickFormatter={v=>dateLabel(v)} minTickGap={28} tickMargin={8}/>
        <YAxis {...axis} width={45} tickFormatter={short}/><Tooltip labelFormatter={v=>dateLabel(v,true)} formatter={v=>[latency?ms(v):number(v),latency?'Mean p95':'Requests']}/>
        <Area dataKey="value" type="linear" stroke={color} strokeWidth={2.5} fill="url(#area-fill)" isAnimationActive={false} dot={days.length === 1}/>
      </AreaChart></ResponsiveContainer></div>
    </article>
    <article className="panel plot"><h2>Usage by service</h2><p>Total requests per service</p><div className="bar-chart"><ResponsiveContainer width="100%" height="100%">
      <BarChart data={services} layout="vertical" margin={{left:0,right:12,top:8,bottom:0}}><XAxis type="number" {...axis} tickFormatter={short} tickCount={4}/>
        <YAxis type="category" dataKey="name" {...axis} width={93} interval={0}/><Tooltip formatter={v=>[number(v),'Requests']} cursor={{fill:'#f2f5fa'}}/>
        <Bar dataKey="value" barSize={10} radius={[0,4,4,0]} isAnimationActive={false}>{services.map((s,i)=><Cell key={s.name} fill={i===0 ? '#2b55ab' : '#7399df'}/>)}</Bar>
      </BarChart></ResponsiveContainer></div></article></section>
}
