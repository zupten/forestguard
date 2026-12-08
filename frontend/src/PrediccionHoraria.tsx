import { useEffect, useState } from 'react'

type ValorHorario = {
    periodo: string
    value: string
}

type VientoHorario = {
    periodo: string
    direccion?: string[]
    velocidad?: string[]
    value?: string
}

type Dia = {
    fecha: string
    temperatura?: ValorHorario[]
    humedadRelativa?: ValorHorario[]
    precipitacion?: ValorHorario[]
    vientoAndRachaMax?: VientoHorario[]
}

type Prediccion = {
    elaborado: string
    obtenidoEn: string
    datos: {
        nombre: string
        prediccion: {
            dia: Dia[]
        }
    }[]
}

function buscar(valores: ValorHorario[] | undefined, hora: string) {
    const valor = valores?.find((dato) => dato.periodo === hora)?.value
    return valor == null || valor.trim() === '' ? '—' : valor
}

function buscarViento(
    valores: VientoHorario[] | undefined,
    hora: string,
) {
    const viento = valores?.find(
        (dato) =>
            dato.periodo === hora &&
            (dato.direccion !== undefined || dato.velocidad !== undefined),
    )

    const racha = valores?.find(
        (dato) =>
            dato.periodo === hora &&
            dato.value !== undefined &&
            dato.direccion === undefined &&
            dato.velocidad === undefined,
    )

    return {
        direccion: viento?.direccion?.filter((v) => v.trim()).join(' / ') || '—',
        velocidad: viento?.velocidad?.filter((v) => v.trim()).join(' / ') || '—',
        racha: racha?.value?.trim() || '—',
    }
}

export default function PrediccionHoraria() {
    const [datos, setDatos] = useState<Prediccion | null>(null)
    const [error, setError] = useState('')
    const [consulta, setConsulta] = useState(0)

    useEffect(() => {
        const cancelacion = new AbortController()

        async function cargar() {
            try {
                const respuesta = await fetch(
                    '/api/meteorologia/predicciones/horarias/46231',
                    { signal: cancelacion.signal },
                )

                if (!respuesta.ok) {
                    throw new Error(
                        respuesta.status === 404
                            ? 'No hay una predicción guardada para Simat.'
                            : 'No se pudo consultar la predicción. Comprueba la API.',
                    )
                }

                const resultado: Prediccion = await respuesta.json()

                if (!resultado.datos?.[0]?.prediccion?.dia?.length) {
                    throw new Error('La predicción no contiene datos diarios.')
                }

                if (!cancelacion.signal.aborted) {
                    setDatos(resultado)
                }
            } catch (causa) {
                if (cancelacion.signal.aborted) return
                setError(
                    causa instanceof Error
                        ? causa.message
                        : 'No se pudo consultar la predicción.',
                )
            }
        }

        void cargar()
        return () => cancelacion.abort()
    }, [consulta])
    const ahora = new Date()
    const hoy = [
        ahora.getFullYear(),
        String(ahora.getMonth() + 1).padStart(2, '0'),
        String(ahora.getDate()).padStart(2, '0'),
    ].join('-')

    const fechas = datos?.datos[0].prediccion.dia
        .map((dia) => dia.fecha.slice(0, 10))
        .sort() ?? []

    const ultimaFecha = fechas.at(-1)

    const coberturaFinalizada =
        ultimaFecha !== undefined && ultimaFecha < hoy

    const descargaAntigua =
        datos !== null &&
        ahora.getTime() - new Date(datos.obtenidoEn).getTime() >
        24 * 60 * 60 * 1000
    function recargar() {
        setDatos(null)
        setError('')
        setConsulta((valor) => valor + 1)
    }

    return (
        <aside className="prediccion-panel" aria-label="Predicción horaria">
            <h2>Predicción horaria · Simat</h2>

            <button
                type="button"
                onClick={recargar}
                disabled={!datos && !error}
            >
                Volver a consultar
            </button>

            <div role="status">
                {!datos && !error && <p>Cargando predicción...</p>}
                {error && <p>{error}</p>}
            </div>

            {datos && (
                <>
                    <p>
                        <strong>{datos.datos[0].nombre}</strong>
                        <br />
                        Elaborada: {datos.elaborado.replace('T', ' ')}
                        <br />
                        Descargada:{' '}
                        {new Date(datos.obtenidoEn).toLocaleString('es-ES')}
                    </p>

                    <p className="prediccion-aviso">
                        <strong>
                            {coberturaFinalizada
                                ? 'El periodo de esta predicción ya ha finalizado.'
                                : descargaAntigua
                                    ? 'Predicción descargada hace más de 24 horas.'
                                    : 'Predicción almacenada.'}
                        </strong>
                        <br />
                        {coberturaFinalizada || descargaAntigua
                            ? 'Importa una nueva predicción para consultar información actualizada.'
                            : 'Comprueba la fecha de elaboración y los periodos disponibles.'}
                        <br />
                        «Volver a consultar» solo lee la base de datos; no descarga datos de AEMET.
                    </p>

                    {datos.datos[0].prediccion.dia.map((dia) => {
                        const horas = [...new Set(
                            [
                                ...(dia.temperatura ?? []),
                                ...(dia.humedadRelativa ?? []),
                                ...(dia.precipitacion ?? []),
                                ...(dia.vientoAndRachaMax ?? []),
                            ]
                                .map((valor) => valor.periodo)
                                .filter((hora) => /^(0[0-9]|1[0-9]|2[0-3])$/.test(hora)),
                        )].sort()

                        return (
                            <details key={dia.fecha}>
                                <summary>{dia.fecha.slice(0, 10)}</summary>

                                <div
                                    className="prediccion-tabla"
                                    role="region"
                                    aria-label={`Predicción del ${dia.fecha.slice(0, 10)}`}
                                    tabIndex={0}
                                >
                                    <table>
                                        <caption>Valores por periodo horario de AEMET</caption>
                                        <thead>
                                            <tr>
                                                <th scope="col">Hora</th>
                                                <th scope="col">°C</th>
                                                <th scope="col">HR %</th>
                                                <th scope="col">mm</th>
                                                <th scope="col">Dir.</th>
                                                <th scope="col">Viento<br />km/h</th>
                                                <th scope="col">Racha<br />km/h</th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            {horas.map((hora) => {
                                                const viento = buscarViento(dia.vientoAndRachaMax, hora)

                                                return (
                                                    <tr key={hora}>
                                                        <th scope="row">{hora}:00</th>
                                                        <td>{buscar(dia.temperatura, hora)}</td>
                                                        <td>{buscar(dia.humedadRelativa, hora)}</td>
                                                        <td>{buscar(dia.precipitacion, hora)}</td>
                                                        <td>{viento.direccion}</td>
                                                        <td>{viento.velocidad}</td>
                                                        <td>{viento.racha}</td>
                                                    </tr>
                                                )
                                            })}
                                        </tbody>
                                    </table>
                                </div>
                            </details>
                        )
                    })}

                    <p className="prediccion-nota">
                        Fuente: AEMET · HR: humedad relativa · mm: precipitación.
                        Dir.: dirección de procedencia del viento (SO: suroeste).
                        Viento y racha máxima en km/h.
                        «—» indica ausencia de datos.
                    </p>
                </>
            )}
        </aside>
    )
}