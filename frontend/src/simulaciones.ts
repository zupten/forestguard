import * as L from 'leaflet'

type Resultado = {
  titulo: string
  unidad: string
  imagen: string
  bounds: [[number, number], [number, number]]
  leyenda: { etiqueta: string; color: string }[]
  interpretacion?: string
  descripcion: string
}

// Un solo resultado visible para no mezclar escalas de colores.
export function agregarSimulaciones(mapa: L.Map, signal: AbortSignal): () => void {
  let destruido = false
  let capa: L.ImageOverlay | null = null
  let version = 0
  let opacidad = 0.7
  const panel = L.DomUtil.create('section', 'panel-simulacion')
  panel.setAttribute('aria-label', 'Resultados de simulación')
  L.DomEvent.disableClickPropagation(panel)
  L.DomEvent.disableScrollPropagation(panel)
  const titulo = document.createElement('h2')
  titulo.textContent = 'Simulación local · Barx'
  const etiqueta = document.createElement('label')
  etiqueta.textContent = 'Resultado'
  const selector = document.createElement('select')
  selector.style.cssText = 'display:block;width:100%;margin:6px 0;padding:5px;border:1px solid #94a3b8'
  for (const [id, nombre] of [
    ['velocidad_propagacion', 'Velocidad de propagación'],
    ['longitud_llama', 'Longitud de llama'],
    ['intensidad_linea_fuego', 'Intensidad de la línea de fuego'],
  ]) selector.add(new Option(nombre, id))
  etiqueta.append(selector)
  const visible = document.createElement('input')
  visible.type = 'checkbox'
  visible.checked = true
  const visibilidad = document.createElement('label')
  visibilidad.append(visible, document.createTextNode(' Mostrar resultado'))
  const estado = document.createElement('p')
  estado.setAttribute('role', 'status')
  const unidad = document.createElement('p')
  const lista = document.createElement('ul')
  lista.className = 'leyenda-simulacion'
  const control = document.createElement('label')
  control.className = 'control-opacidad'
  const valor = document.createElement('span')
  valor.textContent = 'Opacidad: 70 %'
  const slider = document.createElement('input')
  slider.type = 'range'
  slider.min = '0'
  slider.max = '100'
  slider.step = '5'
  slider.value = '70'
  slider.setAttribute('aria-label', 'Opacidad del resultado')
  control.append(valor, slider)
  const centrar = document.createElement('button')
  centrar.type = 'button'
  centrar.textContent = 'Ver área simulada'
  centrar.style.cssText = 'cursor:pointer;text-decoration:underline'
  centrar.disabled = true
  const detalles = document.createElement('details')
  const resumen = document.createElement('summary')
  resumen.textContent = 'Cómo interpretar el mapa'
  const explicacion = document.createElement('p')
  const escenario = document.createElement('p')
  detalles.append(resumen, explicacion, escenario)
  panel.append(titulo, etiqueta, visibilidad, estado, unidad, lista, control, centrar, detalles)
  const Panel = L.Control.extend({ onAdd: () => panel })
  const widget = new Panel({ position: 'bottomright' }).addTo(mapa)

  slider.oninput = () => {
    opacidad = Number(slider.value) / 100
    capa?.setOpacity(opacidad)
    valor.textContent = `Opacidad: ${slider.value} %`
  }
  visible.onchange = () => {
    if (!capa) return
    if (visible.checked) capa.addTo(mapa)
    else capa.remove()
  }
  centrar.onclick = () => {
    if (capa) mapa.fitBounds(capa.getBounds(), { padding: [30, 30] })
  }

  async function cargar() {
    const actual = ++version
    capa?.remove()
    capa = null
    lista.replaceChildren()
    unidad.textContent = ''
    explicacion.textContent = ''
    escenario.textContent = ''
    centrar.disabled = true
    estado.textContent = 'Cargando resultado...'
    try {
      const ruta = '/simulaciones/barx'
      const respuesta = await fetch(`${ruta}/${selector.value}.json`, { signal })
      if (!respuesta.ok || !respuesta.headers.get('content-type')?.includes('application/json')) {
        throw new Error('Faltan los archivos exportados. Ejecuta exportar_velocidad_web.py.')
      }
      const datos: Resultado = await respuesta.json()
      // Descartar respuestas anteriores si cambia rapidamente la seleccion.
      if (destruido || signal.aborted || actual !== version) return
      const imagen = new Image()
      await new Promise<void>((resolve, reject) => {
        imagen.onload = () => resolve()
        imagen.onerror = () => reject(new Error('No se pudo cargar la imagen del resultado.'))
        imagen.src = `${ruta}/${datos.imagen}`
      })
      if (destruido || signal.aborted || actual !== version) return
      capa = L.imageOverlay(imagen.src, datos.bounds, {
        opacity: opacidad,
        className: 'simulacion-raster',
        attribution: 'FlamMap local · Escenario de demostración',
      })
      if (visible.checked) capa.addTo(mapa)
      estado.textContent = datos.titulo
      unidad.textContent = `Unidad: ${datos.unidad}`
      for (const entrada of datos.leyenda) {
        const fila = document.createElement('li')
        const muestra = document.createElement('span')
        muestra.className = 'leyenda-color'
        muestra.style.backgroundColor = entrada.color
        muestra.setAttribute('aria-hidden', 'true')
        fila.append(muestra, document.createTextNode(`${entrada.etiqueta} ${datos.unidad}`))
        lista.append(fila)
      }
      explicacion.textContent = datos.interpretacion ?? 'Velocidad potencial bajo las condiciones del escenario; no es probabilidad de incendio.'
      escenario.textContent = datos.descripcion
      centrar.disabled = false
    } catch (error) {
      if (destruido || signal.aborted || actual !== version) return
      estado.textContent = error instanceof Error ? error.message : 'Error al cargar el resultado.'
    }
  }
  selector.onchange = () => { void cargar() }
  void cargar()
  return () => {
    destruido = true
    version++
    capa?.remove()
    widget.remove()
  }
}
