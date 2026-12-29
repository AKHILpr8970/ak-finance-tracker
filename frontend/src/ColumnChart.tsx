import { useEffect, useRef, useState, type KeyboardEvent } from 'react'
import { formatAmount } from './format'

export type Series = { name: string; color: string; values: number[] }

type Props = {
  title: string
  /** Short names under the columns */
  labels: string[]
  /** Full names for the tooltip */
  longLabels: string[]
  series: Series[]
}

const HEIGHT = 240
const MARGIN = { top: 12, right: 8, bottom: 26, left: 64 }
const GAP = 2

/** Round steps from zero to just above the largest value. */
function ticksFor(max: number) {
  if (max <= 0) return [0]
  const rough = max / 4
  const power = 10 ** Math.floor(Math.log10(rough))
  const step = [1, 2, 5, 10].map((n) => n * power).find((n) => n >= rough)!
  const count = Math.ceil(max / step)
  return Array.from({ length: count + 1 }, (_, i) => i * step)
}

/** 1,25,000 becomes 1.25L, the way large amounts are written in India. */
function shortAmount(value: number, max: number) {
  if (max < 10_000) return value.toLocaleString('en-IN')
  if (max < 100_000) return `${(value / 1_000).toLocaleString('en-IN')}K`
  if (max < 10_000_000) return `${(value / 100_000).toLocaleString('en-IN')}L`
  return `${(value / 10_000_000).toLocaleString('en-IN')}Cr`
}

/** A column with rounded top corners, standing on the baseline. */
function columnPath(x: number, y: number, width: number, height: number) {
  const r = Math.min(4, width / 2, height)
  return `M${x},${y + height}V${y + r}Q${x},${y} ${x + r},${y}H${x + width - r}Q${x + width},${y} ${x + width},${y + r}V${y + height}Z`
}

export function ColumnChart({ title, labels, longLabels, series }: Props) {
  const box = useRef<HTMLDivElement>(null)
  const [width, setWidth] = useState(0)
  const [active, setActive] = useState<number | null>(null)

  useEffect(() => {
    const observer = new ResizeObserver(([entry]) => setWidth(entry.contentRect.width))
    observer.observe(box.current!)
    return () => observer.disconnect()
  }, [])

  const ticks = ticksFor(Math.max(0, ...series.flatMap((s) => s.values)))
  const top = ticks[ticks.length - 1] || 1
  const plotWidth = Math.max(0, width - MARGIN.left - MARGIN.right)
  const plotHeight = HEIGHT - MARGIN.top - MARGIN.bottom
  const band = plotWidth / labels.length
  const column = Math.min(24, (band * 0.7 - GAP * (series.length - 1)) / series.length)
  const y = (value: number) => MARGIN.top + plotHeight * (1 - value / top)
  const labelEvery = Math.max(1, Math.ceil(28 / band))

  function onKeyDown(event: KeyboardEvent) {
    const step = { ArrowLeft: -1, ArrowRight: 1 }[event.key]
    if (event.key === 'Escape') setActive(null)
    if (!step) return
    event.preventDefault()
    setActive((old) => Math.min(labels.length - 1, Math.max(0, (old ?? -1) + step)))
  }

  const activeX = active === null ? 0 : MARGIN.left + band * (active + 0.5)

  return (
    <div className="chart" ref={box}>
      {series.length > 1 && (
        <ul className="legend">
          {series.map((s) => (
            <li key={s.name}>
              <span style={{ background: s.color }} />
              {s.name}
            </li>
          ))}
        </ul>
      )}
      <div className="plot" onPointerLeave={() => setActive(null)}>
        {width > 0 && (
          <svg
            width={width}
            height={HEIGHT}
            role="img"
            aria-label={`${title}. Use the left and right arrow keys to read each value.`}
            tabIndex={0}
            onKeyDown={onKeyDown}
            onBlur={() => setActive(null)}
          >
            {ticks.map((tick) => (
              <g key={tick}>
                <line
                  className={tick === 0 ? 'baseline' : 'grid'}
                  x1={MARGIN.left}
                  x2={width - MARGIN.right}
                  y1={y(tick)}
                  y2={y(tick)}
                />
                <text x={MARGIN.left - 8} y={y(tick)} dy="0.32em" textAnchor="end">
                  {tick === 0 ? '₹0' : `₹${shortAmount(tick, top)}`}
                </text>
              </g>
            ))}
            {labels.map((label, i) => {
              const center = MARGIN.left + band * (i + 0.5)
              const start = center - (column * series.length + GAP * (series.length - 1)) / 2
              return (
                <g key={i} opacity={active === null || active === i ? 1 : 0.45}>
                  {series.map(
                    (s, k) =>
                      s.values[i] > 0 && (
                        <path
                          key={s.name}
                          fill={s.color}
                          d={columnPath(
                            start + k * (column + GAP),
                            y(s.values[i]),
                            column,
                            y(0) - y(s.values[i]),
                          )}
                        />
                      ),
                  )}
                  {i % labelEvery === 0 && (
                    <text x={center} y={HEIGHT - 8} textAnchor="middle">
                      {label}
                    </text>
                  )}
                  <rect
                    x={center - band / 2}
                    y={MARGIN.top}
                    width={band}
                    height={plotHeight + MARGIN.bottom}
                    fill="transparent"
                    onPointerEnter={() => setActive(i)}
                  />
                </g>
              )
            })}
          </svg>
        )}
        {active !== null && (
          <div
            className="tooltip"
            role="status"
            // Beside the column, on the side with more room
            style={
              activeX < width / 2
                ? { left: activeX + band / 2 + 4 }
                : { right: width - activeX + band / 2 + 4 }
            }
          >
            <div>{longLabels[active]}</div>
            {series.map((s) => (
              <div key={s.name}>
                <span className="key" style={{ background: s.color }} />
                <strong>{formatAmount(s.values[active])}</strong> {s.name.toLowerCase()}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}
