export const number = value => value == null ? '—' : value.toLocaleString('en-US')
export const money = value => value == null ? '—' : value.toLocaleString('en-US', { style: 'currency', currency: 'USD' })
export const percent = value => value == null ? '—' : value.toFixed(2) + '%'
export const ms = value => value == null ? '—' : Math.round(value).toLocaleString('en-US') + ' ms'
export const short = value => Intl.NumberFormat('en-US', { notation: 'compact', maximumFractionDigits: 1 }).format(value)
export const dateLabel = (value, year = false) => value ? new Date(value + 'T00:00:00Z').toLocaleDateString('en-US', { month: 'short', day: 'numeric', ...(year && {year: 'numeric'}), timeZone: 'UTC' }) : '—'
