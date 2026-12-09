import { codigoMunicipio, describirMunicipio, describirProvincia } from './datos/municipiosEgif'
import { describirCausa } from './datos/causasEgif'
import { useEffect, useMemo, useRef, useState } from 'react'
import * as L from 'leaflet'
import { agregarSimulaciones } from './simulaciones'
import { crearMeteorologiaIncendio } from './meteorologiaIncendio'
import PrediccionHoraria from './PrediccionHoraria'
import EstadisticasIncendios from './EstadisticasIncendios'

const BARX: L.LatLngTuple = [39.016944, -0.304722]
const INCENDIO: L.LatLngTuple = [39.041747, -0.293315]

// Encuadre general que incluye la península, Baleares y Canarias.
const ESPANA = L.latLngBounds([27.5, -18.5], [44.2, 4.5])
const ZONA_PRUEBA = L.latLngBounds(BARX, INCENDIO).pad(0.8)
export default function App() {
  type Incendio = {
    numeroParte: string
    provincia: string
    municipio: string
    fechaDeteccion: string
    latitud: number
    longitud: number
    causaCodigo: string | null
    superficieArbolada: number | null
    superficieNoArbolada: number | null
  }
  const contenedor = useRef<HTMLDivElement>(null)
  const mapa = useRef<L.Map | null>(null)
  const [estado, setEstado] = useState('Cargando incendios...')
  const [anioSeleccionado, setAnioSeleccionado] = useState('')
  const [aniosDisponibles, setAniosDisponibles] = useState<string[]>([])
  const [causaSeleccionada, setCausaSeleccionada] = useState('')
  const [causasDisponibles, setCausasDisponibles] = useState<string[]>([])
  const [superficieMinima, setSuperficieMinima] = useState('')
  const [superficieMaxima, setSuperficieMaxima] = useState('')
  const [municipioSeleccionado, setMunicipioSeleccionado] = useState('')
  const [municipiosDisponibles, setMunicipiosDisponibles] = useState<string[]>([])

  const minimo = superficieMinima === '' ? null : Number(superficieMinima)
  const maximo = superficieMaxima === '' ? null : Number(superficieMaxima)

  const superficieInvalida =
    (minimo !== null && (!Number.isFinite(minimo) || minimo < 0)) ||
    (maximo !== null && (!Number.isFinite(maximo) || maximo < 0)) ||
    (minimo !== null && maximo !== null && minimo > maximo)

  const capaIncendios = useRef<L.FeatureGroup | null>(null)
  const marcadoresIncendios = useRef<
    {
      anio: string
      causa: string
      superficie: number | null
      marcador: L.CircleMarker
      municipio: string
    }[]
  >([])
  const [registrosFiltro, setRegistrosFiltro] = useState<
    {
      anio: string
      causa: string
      superficie: number | null
      marcador: L.CircleMarker
      municipio: string
    }[] | null
  >(null)
  useEffect(() => {
    if (!contenedor.current) return

    const instancia = L.map(contenedor.current)
    mapa.current = instancia

    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution:
        '&copy; <a href="https://www.openstreetmap.org/copyright">' +
        'OpenStreetMap</a> contributors',
    }).addTo(instancia)

    instancia.fitBounds(ESPANA)

    L.circleMarker(BARX, {
      radius: 7,
      color: '#0369a1',
      fillColor: '#38bdf8',
      fillOpacity: 0.9,
    })
      .addTo(instancia)
      .bindPopup(
        '<strong>Estación AEMET BARX</strong><br>' +
        'Indicativo: 8072Y<br>Ubicación de referencia meteorológica.',
      )

    const cancelacion = new AbortController()
    const incendios = L.featureGroup().addTo(instancia)
    capaIncendios.current = incendios
    marcadoresIncendios.current = []
    const limpiarSimulaciones = agregarSimulaciones(instancia, cancelacion.signal)
    L.control.layers({}, { 'Incendios históricos EGIF': incendios }, {
      collapsed: false,
    }).addTo(instancia)

    async function cargarIncendios() {
      try {
        const respuesta = await fetch('/api/incendios', {
          signal: cancelacion.signal,
        })

        if (!respuesta.ok) {
          throw new Error(`HTTP ${respuesta.status}`)
        }

        const datos: Incendio[] = await respuesta.json()
        if (cancelacion.signal.aborted) return

        setAniosDisponibles(
          [...new Set(datos.map((incendio) =>
            incendio.fechaDeteccion.slice(0, 4),
          ))].sort().reverse(),
        )

        setCausasDisponibles(
          [...new Set(
            datos.map((incendio) => incendio.causaCodigo?.trim() || 'SIN_DATO'),
          )].sort((a, b) =>
            describirCausa(a === 'SIN_DATO' ? null : a).localeCompare(
              describirCausa(b === 'SIN_DATO' ? null : b),
              'es',
            ),
          ),
        )
        setMunicipiosDisponibles(
          [...new Set(
            datos.map((incendio) =>
              codigoMunicipio(incendio.provincia, incendio.municipio),
            ),
          )].sort((a, b) => describirMunicipio(a).localeCompare(describirMunicipio(b), 'es')),
        )
        for (const incendio of datos) {
          // Insertar los datos como texto, sin interpretar HTML.
          const contenido = document.createElement('div')
          contenido.className = 'incendio-ficha'
          const titulo = document.createElement('h3')
          titulo.textContent = 'Incendio histórico EGIF'
          const campos = document.createElement('dl')
          for (const [etiqueta, valor] of [
            ['Parte', incendio.numeroParte],
            ['Provincia', describirProvincia(incendio.provincia)],
            ['Municipio', describirMunicipio(codigoMunicipio(incendio.provincia, incendio.municipio))],
            ['Detección', incendio.fechaDeteccion.replace('T', ' ')],
            ['Causa', describirCausa(incendio.causaCodigo)],
            ['Superficie arbolada (ha)', incendio.superficieArbolada?.toLocaleString('es-ES', {
              maximumFractionDigits: 4,
            }) ?? 'Sin datos'],
            ['Superficie no arbolada (ha)', incendio.superficieNoArbolada?.toLocaleString('es-ES', {
              maximumFractionDigits: 4,
            }) ?? 'Sin datos'],
          ]) {
            const termino = document.createElement('dt')
            termino.textContent = etiqueta
            const detalle = document.createElement('dd')
            detalle.textContent = valor
            campos.append(termino, detalle)
          }
          const nota = document.createElement('p')
          nota.className = 'incendio-nota'
          nota.textContent = ''
          contenido.append(titulo, campos, nota)

          const marcador = L.circleMarker(
            [incendio.latitud, incendio.longitud],
            {
              radius: 5,
              color: '#b91c1c',
              fillColor: '#f87171',
              fillOpacity: 0.8,
            },
          )
            .bindPopup(contenido, {
              className: 'incendio-popup',
              minWidth: 280,
              maxWidth: 330,
              maxHeight: 360,
            })
            .addTo(incendios)
          marcadoresIncendios.current.push({
            municipio: codigoMunicipio(incendio.provincia, incendio.municipio),
            anio: incendio.fechaDeteccion.slice(0, 4),
            causa: incendio.causaCodigo?.trim() || 'SIN_DATO',
            superficie:
              incendio.superficieArbolada != null &&
                incendio.superficieNoArbolada != null
                ? incendio.superficieArbolada + incendio.superficieNoArbolada
                : null,
            marcador,
          })

          contenido.append(
            crearMeteorologiaIncendio(
              incendio.numeroParte,
              cancelacion.signal,
              () => {
                if (marcador.isPopupOpen()) {
                  marcador.getPopup()?.update()
                }
              },
            ),
          )
        }
        setRegistrosFiltro([...marcadoresIncendios.current])
        setEstado(`${datos.length} incendios históricos cargados`)

        if (datos.length > 0) {
          instancia.fitBounds(incendios.getBounds(), {
            padding: [20, 20],
            maxZoom: 12,
          })
        }
      } catch (error) {
        if (cancelacion.signal.aborted) return

        console.error('Error al cargar los incendios:', error)
        setEstado('No se pudieron cargar los incendios. Comprueba la API.')
      }
    }

    void cargarIncendios()

    // Actualizar el mapa si cambia el tamaño de su contenedor.
    const observador = new ResizeObserver(() => {
      instancia.invalidateSize()
    })
    observador.observe(contenedor.current)

    // Liberar recursos al desmontar el componente.
    return () => {
      cancelacion.abort()
      limpiarSimulaciones()
      observador.disconnect()
      capaIncendios.current = null
      marcadoresIncendios.current = []
      instancia.remove()
      mapa.current = null
    }
  }, [])

  const visibles = useMemo(() => {
    if (superficieInvalida) return []

    const filtrarSuperficie = minimo !== null || maximo !== null

    return (registrosFiltro ?? []).filter(
      ({ anio, causa, municipio, superficie }) =>
        (anioSeleccionado === '' || anio === anioSeleccionado) &&
        (municipioSeleccionado === '' || municipio === municipioSeleccionado) &&
        (causaSeleccionada === '' || causa === causaSeleccionada) &&
        (
          !filtrarSuperficie ||
          (
            superficie !== null &&
            (minimo === null || superficie >= minimo) &&
            (maximo === null || superficie <= maximo)
          )
        ),
    )
  }, [
    registrosFiltro,
    anioSeleccionado,
    causaSeleccionada,
    minimo,
    maximo,
    superficieInvalida,
    municipioSeleccionado,
  ])

  // El efecto solo sincroniza los marcadores de Leaflet.
  useEffect(() => {
    const capa = capaIncendios.current
    if (!capa) return

    mapa.current?.closePopup()
    capa.clearLayers()

    for (const { marcador } of visibles) {
      capa.addLayer(marcador)
    }
  }, [visibles])

  // El texto se calcula directamente, sin actualizar otro estado.
  const descripcionCausa = causaSeleccionada === ''
    ? 'todas las causas'
    : describirCausa(
      causaSeleccionada === 'SIN_DATO' ? null : causaSeleccionada,
    )

  const descripcionSuperficie = minimo !== null || maximo !== null
    ? ` · superficie: ${minimo ?? 0}–${maximo ?? 'sin límite'} ha`
    : ''
  const descripcionMunicipio = municipioSeleccionado === ''
    ? 'todos los municipios'
    : describirMunicipio(municipioSeleccionado)
  const estadoVisible = registrosFiltro === null
    ? estado
    : superficieInvalida
      ? 'Rango de superficie incorrecto.'
      : `${visibles.length} incendios históricos · ${anioSeleccionado || 'todos los años'
      } · ${descripcionMunicipio} · ${descripcionCausa}${descripcionSuperficie}`

  return (
    <main className="flex h-full flex-col bg-slate-100 text-slate-900">
      <header className="border-b border-slate-200 bg-white px-5 py-4">
        <h1 className="text-2xl font-bold text-emerald-800">
          ForestGuard
        </h1>
        <p className="mt-1 text-sm text-slate-600">
          Exploración territorial · Prototipo del TFG
        </p>

        <nav aria-label="Encuadre del mapa" className="mt-3 flex gap-3">
          <button
            type="button"
            className="cursor-pointer rounded bg-slate-800 px-4 py-2 text-sm text-white hover:bg-slate-700"
            onClick={() => mapa.current?.fitBounds(ESPANA)}
          >
            Ver España
          </button>
          <button
            type="button"
            className="cursor-pointer rounded bg-emerald-700 px-4 py-2 text-sm text-white hover:bg-emerald-600"
            onClick={() =>
              mapa.current?.fitBounds(ZONA_PRUEBA, { maxZoom: 14 })
            }
          >
            Zona de prueba
          </button>
        </nav>
        <label className="mt-3 flex items-center gap-2 text-sm">
          Año del incendio
          <select
            className="rounded border border-slate-300 bg-white px-3 py-2"
            value={anioSeleccionado}
            onChange={(evento) => setAnioSeleccionado(evento.target.value)}
            disabled={aniosDisponibles.length === 0}
          >
            <option value="">Todos los años</option>
            {aniosDisponibles.map((anio) => (
              <option key={anio} value={anio}>
                {anio}
              </option>
            ))}
          </select>
        </label>
        <label className="mt-3 flex items-center gap-2 text-sm">
          Municipio
          <select
            className="min-w-0 max-w-full rounded border border-slate-300 bg-white px-3 py-2"
            value={municipioSeleccionado}
            onChange={(evento) => setMunicipioSeleccionado(evento.target.value)}
            disabled={municipiosDisponibles.length === 0}
          >
            <option value="">Todos los municipios</option>
            {municipiosDisponibles.map((municipio) => (
              <option key={municipio} value={municipio}>
                {describirMunicipio(municipio)}
              </option>
            ))}
          </select>
        </label>
        <label className="mt-3 flex items-center gap-2 text-sm">
          Causa del incendio
          <select
            className="min-w-0 max-w-full rounded border border-slate-300 bg-white px-3 py-2"
            value={causaSeleccionada}
            onChange={(evento) => setCausaSeleccionada(evento.target.value)}
            disabled={causasDisponibles.length === 0}
          >
            <option value="">Todas las causas</option>
            {causasDisponibles.map((causa) => (
              <option key={causa} value={causa}>
                {describirCausa(causa === 'SIN_DATO' ? null : causa)}
              </option>
            ))}
          </select>
        </label>
        <div className="mt-3 flex flex-wrap items-center gap-3 text-sm">
          <label className="flex items-center gap-2">
            Superficie mínima (ha)
            <input
              type="number"
              min="0"
              step="any"
              placeholder="Sin mínimo"
              value={superficieMinima}
              onChange={(evento) => setSuperficieMinima(evento.target.value)}
              className="w-32 rounded border border-slate-300 bg-white px-3 py-2"
            />
          </label>

          <label className="flex items-center gap-2">
            Superficie máxima (ha)
            <input
              type="number"
              min="0"
              step="any"
              placeholder="Sin máximo"
              value={superficieMaxima}
              onChange={(evento) => setSuperficieMaxima(evento.target.value)}
              className="w-32 rounded border border-slate-300 bg-white px-3 py-2"
            />
          </label>
        </div>

        {superficieInvalida && (
          <p role="alert" className="mt-2 text-sm text-red-700">
            Introduce valores no negativos y un mínimo menor o igual al máximo.
          </p>
        )}
      </header>

      <div className="vista-territorial min-h-0 flex-1">
        <section aria-label="Mapa de estudio" className="mapa-estudio">
          <div ref={contenedor} />
        </section>

        <PrediccionHoraria />
      </div>
      <EstadisticasIncendios
        registros={visibles}
        mensaje={
          registrosFiltro === null
            ? estado
            : superficieInvalida
              ? 'Corrige el rango de superficie para consultar las estadísticas.'
              : null
        }
      />
      <footer className="border-t border-slate-200 bg-white px-5 py-3 text-sm">
        <p role="status">{estadoVisible}</p>
        <p>
          Azul: estación BARX · Rojo: incendios históricos EGIF.
          Simulación local con parámetros de copas simplificados.
          No representa incendios activos ni una predicción validada.
        </p>
      </footer>
    </main>
  )
}