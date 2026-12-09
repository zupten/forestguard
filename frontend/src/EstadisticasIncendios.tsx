import { useMemo, useState } from 'react'
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'

type Props = {
  registros: readonly { anio: string }[]
  mensaje: string | null
}

export default function EstadisticasIncendios({
  registros,
  mensaje,
}: Props) {
  const [abierto, setAbierto] = useState(false)

  const datos = useMemo(() => {
    const conteo = new Map<string, number>()

    for (const { anio } of registros) {
      conteo.set(anio, (conteo.get(anio) ?? 0) + 1)
    }

    return [...conteo.entries()]
      .sort(([a], [b]) => a.localeCompare(b))
      .map(([anio, total]) => ({ anio, total }))
  }, [registros])

  return (
    <section className="estadisticas-incendios">
      <button
        type="button"
        aria-expanded={abierto}
        aria-controls="grafico-incendios"
        onClick={() => setAbierto((valor) => !valor)}
      >
        {abierto ? '▾' : '▸'} Estadísticas de incendios
      </button>

      {abierto && (
        <div id="grafico-incendios">
          {mensaje ? (
            <p>{mensaje}</p>
          ) : registros.length === 0 ? (
            <p>No hay incendios que coincidan con los filtros.</p>
          ) : (
            <>
              <h2>Incendios por año · filtros actuales</h2>
              <p>Total: {registros.length.toLocaleString('es-ES')}</p>

              <div className="grafico-incendios-contenedor">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart
                    data={datos}
                    margin={{ top: 10, right: 20, bottom: 5, left: 0 }}
                    accessibilityLayer
                  >
                    <CartesianGrid strokeDasharray="3 3" vertical={false} />
                    <XAxis dataKey="anio" />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Bar
                      dataKey="total"
                      name="Incendios"
                      fill="#0369a1"
                      maxBarSize={60}
                      isAnimationActive={false}
                    />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </>
          )}
        </div>
      )}
    </section>
  )
}