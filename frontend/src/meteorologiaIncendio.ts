type ObservacionDiaria = {
  fecha: string
  nombre: string
  temperatura_media_c: number | null
  temperatura_minima_c: number | null
  temperatura_maxima_c: number | null
  precipitacion_mm: number | null
  estado_precipitacion: string
  humedad_media_pct: number | null
  viento_medio_ms: number | null
  racha_maxima_ms: number | null
}

type AsociacionMeteorologica = {
  estado: string
  estacion: string | null
  distanciaKm: number | null
  observacionDiaria: ObservacionDiaria | null
}

function numero(valor: number | null, unidad: string): string {
  return valor == null
    ? 'Sin datos'
    : `${valor.toLocaleString('es-ES', {
        maximumFractionDigits: 2,
      })} ${unidad}`
}

export function crearMeteorologiaIncendio(
  numeroParte: string,
  signal: AbortSignal,
  actualizarPopup: () => void,
): HTMLElement {
  const panel = document.createElement('section')
  panel.className = 'meteorologia-incendio'

  const boton = document.createElement('button')
  boton.type = 'button'
  boton.textContent = 'Ver meteorología del día'

  const resultado = document.createElement('div')
  resultado.setAttribute('aria-live', 'polite')

  panel.append(boton, resultado)

  boton.addEventListener('click', async () => {
    boton.disabled = true
    resultado.textContent = 'Consultando meteorología...'
    actualizarPopup()

    try {
      const respuesta = await fetch(
        `/api/incendios/${encodeURIComponent(numeroParte)}/meteorologia?radioKm=25`,
        { signal },
      )

      if (!respuesta.ok) {
        throw new Error(`HTTP ${respuesta.status}`)
      }

      const datos: AsociacionMeteorologica = await respuesta.json()
      if (signal.aborted) return

      resultado.replaceChildren()

      if (datos.estado === 'ASOCIADA' && datos.observacionDiaria) {
        const dato = datos.observacionDiaria
        const campos = document.createElement('dl')

        const estadosPrecipitacion: Record<string, string> = {
          INAPRECIABLE: 'Inapreciable',
          ACUMULADA: 'Acumulada; sin valor diario disponible',
          SIN_DATO: 'Sin datos',
        }

        const precipitacion =
          dato.estado_precipitacion === 'MEDIDA'
            ? numero(dato.precipitacion_mm, 'mm')
            : estadosPrecipitacion[dato.estado_precipitacion] ?? 'Sin datos'

        const filas = [
          ['Estación', `${dato.nombre} (${datos.estacion ?? '—'})`],
          ['Distancia', numero(datos.distanciaKm, 'km')],
          ['Fecha de observación', dato.fecha],
          ['Temperatura media', numero(dato.temperatura_media_c, '°C')],
          ['Temperatura mínima', numero(dato.temperatura_minima_c, '°C')],
          ['Temperatura máxima', numero(dato.temperatura_maxima_c, '°C')],
          ['Precipitación', precipitacion],
          ['Humedad media', numero(dato.humedad_media_pct, '%')],
          ['Viento medio', numero(dato.viento_medio_ms, 'm/s')],
          ['Racha máxima', numero(dato.racha_maxima_ms, 'm/s')],
        ]

        for (const [etiqueta, valor] of filas) {
          const termino = document.createElement('dt')
          termino.textContent = etiqueta
          const detalle = document.createElement('dd')
          detalle.textContent = valor
          campos.append(termino, detalle)
        }

        const nota = document.createElement('p')
        nota.textContent =
          'Fuente: AEMET. Resumen del día completo, no del instante de inicio del incendio.'

        resultado.append(campos, nota)
      } else if (datos.estado === 'SIN_GEOMETRIA') {
        resultado.textContent =
          'El incendio no tiene coordenadas para buscar una estación.'
      } else if (datos.estado === 'SIN_OBSERVACION_EN_RADIO_Y_FECHA') {
        resultado.textContent =
          'No hay observaciones disponibles para ese día en un radio de 25 km.'
      } else {
        throw new Error('Respuesta meteorológica inesperada')
      }

      boton.textContent = 'Actualizar consulta'
    } catch (error) {
      if (signal.aborted) return
      console.error('Error al consultar meteorología:', error)
      resultado.textContent =
        'No se pudo consultar la meteorología. Comprueba la API e inténtalo de nuevo.'
      boton.textContent = 'Reintentar'
    } finally {
      if (!signal.aborted) {
        boton.disabled = false
        actualizarPopup()
      }
    }
  })

  return panel
}