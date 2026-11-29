// src/pages/produccion/MortalidadPanel.jsx
// ─────────────────────────────────────────────────────────────────────────────
// Mortalidad de peces de una siembra:
//   · resumen (muertes y tasa), historial de registros y registro nuevo
//   · riesgo calculado por reglas (siempre, gratis)
//   · "Analizar con IA": explicación y recomendaciones de Gemini
// Lo usan la vista del productor/admin (SiembraCard) y la del biólogo.
// ─────────────────────────────────────────────────────────────────────────────
import { useState, useEffect, useCallback } from 'react'
import { Skull, Plus, Trash2, Sparkles, ShieldAlert, X, AlertCircle, Calendar } from 'lucide-react'
import api from '../../services/api'

const C = {
  teal: '#14B8A6', cyan: '#06B6D4', green: '#10B981',
  amber: '#F59E0B', red: '#EF4444', violet: '#8B5CF6',
}

const NIVEL = {
  BAJO:  { label: 'Riesgo bajo',  color: C.green, bg: '#F0FDF4', border: '#BBF7D0', text: '#166534' },
  MEDIO: { label: 'Riesgo medio', color: C.amber, bg: '#FFFBEB', border: '#FDE68A', text: '#92400E' },
  ALTO:  { label: 'Riesgo alto',  color: C.red,   bg: '#FEF2F2', border: '#FECACA', text: '#991B1B' },
}

const hoyLocal = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
const formatFecha = (f) => {
  if (!f) return '—'
  const [y, m, d] = String(f).slice(0, 10).split('-')
  return `${d}/${m}/${y}`
}
const mensajeError = (err, porDefecto) =>
  err?.response?.data?.message || err?.response?.data?.mensaje || porDefecto

/** Color de la tasa: verde < 5 %, ámbar 5–10 %, rojo > 10 %. */
function colorTasa(tasa) {
  const t = Number(tasa) || 0
  return t > 10 ? C.red : t >= 5 ? C.amber : C.green
}

/** Insignia pequeña con la tasa de mortalidad, para la cabecera de la tarjeta. */
export function BadgeMortalidad({ resumen }) {
  if (!resumen || !resumen.totalMuertes) return null
  const col = colorTasa(resumen.tasaMortalidad)
  return (
    <div title={`${resumen.totalMuertes} peces muertos registrados`} style={{
      display: 'inline-flex', alignItems: 'center', gap: 5,
      background: col + '14', border: `1px solid ${col}40`,
      borderRadius: 999, padding: '3px 10px',
    }}>
      <Skull size={11} color={col} />
      <span style={{ fontSize: 11, fontWeight: 700, color: col }}>
        Mortalidad {Number(resumen.tasaMortalidad).toFixed(1)} %
      </span>
    </div>
  )
}

// Muestra el texto de la IA respetando **negritas** y viñetas simples.
function TextoIa({ texto }) {
  const lineas = String(texto || '').split('\n').filter(l => l.trim() !== '')
  const conNegritas = (l) => l.split(/(\*\*[^*]+\*\*)/g).map((p, i) =>
    p.startsWith('**') && p.endsWith('**')
      ? <strong key={i} style={{ color: '#0F172A' }}>{p.slice(2, -2)}</strong>
      : <span key={i}>{p}</span>)
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
      {lineas.map((l, i) => {
        const vineta = /^\s*[-*•]\s+/.test(l)
        const limpio = l.replace(/^\s*[-*•]\s+/, '')
        return (
          <p key={i} style={{ fontSize: 12.5, color: '#334155', margin: 0, lineHeight: 1.55,
            paddingLeft: vineta ? 14 : 0, position: 'relative' }}>
            {vineta && <span style={{ position: 'absolute', left: 2, color: C.violet }}>•</span>}
            {conNegritas(limpio)}
          </p>
        )
      })}
    </div>
  )
}

// ── Modal de registro ────────────────────────────────────────────────────────
function ModalMortalidad({ siembra, causas, vivos, onClose, onGuardado }) {
  const [form, setForm] = useState({ fecha: hoyLocal(), cantidad: '', causa: '', descripcion: '' })
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)
  const causaSel = causas.find(c => c.codigo === form.causa)

  const enviar = async (e) => {
    e.preventDefault(); setError('')
    const cantidad = parseInt(form.cantidad)
    if (!cantidad || cantidad < 1) { setError('Indique cuántos peces murieron.'); return }
    if (vivos != null && cantidad > vivos) { setError(`La cantidad supera los peces que quedan (${vivos}).`); return }
    if (!form.causa) { setError('Seleccione la causa.'); return }
    if (form.causa === 'OTRA' && !form.descripcion.trim()) { setError('Describa qué pasó.'); return }
    setGuardando(true)
    try {
      await api.post('/mortalidades', {
        idSiembra: siembra.idSiembra, fecha: form.fecha, cantidad,
        causa: form.causa, descripcion: form.descripcion.trim() || null,
      })
      onGuardado()
    } catch (err) {
      setError(mensajeError(err, 'No se pudo guardar el registro.'))
    } finally { setGuardando(false) }
  }

  const input = {
    width: '100%', padding: '10px 12px', borderRadius: 10, border: '1px solid #E2E8F0',
    fontSize: 13, color: '#0F172A', background: '#fff', boxSizing: 'border-box', outline: 'none',
  }
  const label = { fontSize: 12, fontWeight: 600, color: '#475569', margin: '0 0 6px', display: 'block' }

  return (
    <div onClick={onClose} style={{
      position: 'fixed', inset: 0, background: 'rgba(15,23,42,0.45)', backdropFilter: 'blur(4px)',
      display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 1000, padding: 16,
    }}>
      <div onClick={e => e.stopPropagation()} style={{
        background: '#fff', borderRadius: 18, width: '100%', maxWidth: 480,
        maxHeight: '92vh', overflowY: 'auto', boxShadow: '0 20px 60px rgba(0,0,0,0.25)',
      }}>
        <div style={{ padding: '18px 22px', borderBottom: '1px solid #F1F5F9',
          display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <div style={{ width: 36, height: 36, borderRadius: 10, background: '#FEF2F2',
              display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
              <Skull size={18} color={C.red} />
            </div>
            <div>
              <p style={{ fontSize: 15, fontWeight: 800, color: '#0F172A', margin: 0 }}>Registrar mortalidad</p>
              <p style={{ fontSize: 12, color: '#94A3B8', margin: 0 }}>
                {siembra.nombreEspecie} — {siembra.codigoEstanque}
                {vivos != null && ` · quedan ${vivos.toLocaleString()} peces`}
              </p>
            </div>
          </div>
          <button onClick={onClose} style={{ border: 'none', background: 'transparent', cursor: 'pointer', color: '#94A3B8' }}>
            <X size={18} />
          </button>
        </div>
        <form onSubmit={enviar} style={{ padding: '18px 22px', display: 'flex', flexDirection: 'column', gap: 14 }}>
          {error && (
            <div style={{ display: 'flex', gap: 8, alignItems: 'flex-start', background: '#FEF2F2',
              border: '1px solid #FECACA', borderRadius: 10, padding: '10px 12px' }}>
              <AlertCircle size={15} color={C.red} style={{ flexShrink: 0, marginTop: 1 }} />
              <span style={{ fontSize: 12, color: '#991B1B' }}>{error}</span>
            </div>
          )}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 12 }}>
            <div>
              <span style={label}>Fecha *</span>
              <input type="date" required value={form.fecha} max={hoyLocal()}
                min={String(siembra.fechaSiembra || '').slice(0, 10)}
                onChange={e => setForm({ ...form, fecha: e.target.value })} style={input} />
            </div>
            <div>
              <span style={label}>Peces muertos *</span>
              <input type="number" required min="1" max={vivos ?? undefined} value={form.cantidad}
                placeholder="Ej: 25"
                onChange={e => setForm({ ...form, cantidad: e.target.value })} style={input} />
            </div>
          </div>
          <div>
            <span style={label}>Causa *</span>
            <select required value={form.causa} onChange={e => setForm({ ...form, causa: e.target.value })} style={input}>
              <option value="">Seleccione la causa…</option>
              {causas.map(c => <option key={c.codigo} value={c.codigo}>{c.nombre}</option>)}
            </select>
            {causaSel && causaSel.codigo !== 'OTRA' && (
              <p style={{ fontSize: 11.5, color: '#0F766E', background: '#F0FDFA', borderRadius: 8,
                padding: '8px 10px', margin: '8px 0 0', lineHeight: 1.5 }}>
                💡 {causaSel.recomendacion}
              </p>
            )}
          </div>
          <div>
            <span style={label}>{form.causa === 'OTRA' ? 'Describa qué pasó *' : 'Notas (opcional)'}</span>
            <textarea rows={3} maxLength={255} value={form.descripcion}
              placeholder="Ej: aparecieron flotando al amanecer, el agua estaba turbia"
              onChange={e => setForm({ ...form, descripcion: e.target.value })}
              style={{ ...input, resize: 'vertical', fontFamily: 'inherit' }} />
          </div>
          <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end', marginTop: 4 }}>
            <button type="button" onClick={onClose} style={{
              padding: '10px 18px', borderRadius: 10, border: '1px solid #E2E8F0',
              background: '#fff', color: '#475569', fontWeight: 600, fontSize: 13, cursor: 'pointer',
            }}>Cancelar</button>
            <button type="submit" disabled={guardando} style={{
              padding: '10px 18px', borderRadius: 10, border: 'none',
              background: `linear-gradient(135deg, ${C.red}, #DC2626)`, color: '#fff',
              fontWeight: 700, fontSize: 13, cursor: guardando ? 'wait' : 'pointer', opacity: guardando ? 0.7 : 1,
            }}>{guardando ? 'Guardando…' : 'Guardar registro'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}

// ── Panel principal ──────────────────────────────────────────────────────────
export default function MortalidadPanel({ siembra, puedeRegistrar, onCambio }) {
  const [registros, setRegistros] = useState(null)
  const [causas, setCausas] = useState([])
  const [riesgo, setRiesgo] = useState(null)
  const [analisis, setAnalisis] = useState(null)
  const [analizando, setAnalizando] = useState(false)
  const [errorIa, setErrorIa] = useState('')
  const [modal, setModal] = useState(false)
  const id = siembra.idSiembra

  const cargar = useCallback(async () => {
    try {
      const [r, g] = await Promise.all([
        api.get(`/mortalidades/siembra/${id}`),
        api.get(`/mortalidades/siembra/${id}/riesgo`),
      ])
      setRegistros(r.data); setRiesgo(g.data)
    } catch (err) {
      console.error('Error cargando mortalidad:', err)
      setRegistros([])
    }
  }, [id])

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect -- carga de datos desde la API; el estado se actualiza con la respuesta
    cargar()
  }, [cargar])

  useEffect(() => {
    if (!puedeRegistrar) return
    api.get('/mortalidades/causas').then(r => setCausas(r.data)).catch(() => setCausas([]))
  }, [puedeRegistrar])

  const total = registros ? registros.reduce((a, m) => a + (m.cantidad || 0), 0) : 0
  const vivos = siembra.cantidadAlevinos != null ? Math.max(siembra.cantidadAlevinos - total, 0) : null
  const tasa = riesgo?.tasaMortalidad ?? 0
  const enCurso = siembra.estado === 'EN_CURSO'
  const nivel = NIVEL[riesgo?.nivel] || NIVEL.BAJO

  const despuesDeCambio = () => { setAnalisis(null); cargar(); onCambio?.() }

  const eliminar = async (m) => {
    if (!window.confirm(`¿Eliminar el registro de ${m.cantidad} peces del ${formatFecha(m.fecha)}?`)) return
    try { await api.delete(`/mortalidades/${m.idMortalidad}`); despuesDeCambio() }
    catch (err) { window.alert(mensajeError(err, 'No se pudo eliminar el registro.')) }
  }

  const analizarIa = async () => {
    setAnalizando(true); setErrorIa('')
    try {
      const r = await api.post(`/mortalidades/siembra/${id}/analisis-ia`)
      setRiesgo(r.data); setAnalisis(r.data.analisisIa)
    } catch (err) {
      setErrorIa(mensajeError(err, 'No se pudo hacer el análisis con IA. Intente de nuevo.'))
    } finally { setAnalizando(false) }
  }

  return (
    <div style={{ marginTop: 18 }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 12, flexWrap: 'wrap', gap: 8 }}>
        <p style={{ fontSize: 13, fontWeight: 700, color: '#0F172A', margin: 0, display: 'flex', alignItems: 'center', gap: 6 }}>
          <Skull size={15} color={C.red} /> Mortalidad
        </p>
        {puedeRegistrar && enCurso && (
          <button onClick={() => setModal(true)} style={{
            display: 'inline-flex', alignItems: 'center', gap: 6,
            background: `linear-gradient(135deg, ${C.red}, #DC2626)`, color: '#fff',
            border: 'none', borderRadius: 8, padding: '6px 12px', fontSize: 12, fontWeight: 700,
            cursor: 'pointer', boxShadow: `0 2px 8px ${C.red}30`,
          }}>
            <Plus size={12} /> Registrar mortalidad
          </button>
        )}
      </div>

      {registros === null ? (
        <div style={{ height: 64, borderRadius: 10, background: '#F1F5F9' }} />
      ) : (
        <>
          {/* Resumen */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(110px, 1fr))', gap: 10, marginBottom: 12 }}>
            {[
              ['Peces muertos', total.toLocaleString(), total > 0 ? C.red : '#0F172A'],
              ['Tasa de mortalidad', `${Number(tasa).toFixed(2)} %`, colorTasa(tasa)],
              ['Últimos 7 días', (riesgo?.muertesUltimos7Dias ?? 0).toLocaleString(), '#0F172A'],
              ['Quedan (aprox.)', vivos != null ? vivos.toLocaleString() : '—', '#0F172A'],
            ].map(([lbl, val, col]) => (
              <div key={lbl} style={{ background: '#F8FAFC', borderRadius: 10, padding: '10px 12px' }}>
                <p style={{ fontSize: 10, color: '#94A3B8', margin: '0 0 3px', fontWeight: 600, textTransform: 'uppercase', letterSpacing: '0.04em' }}>{lbl}</p>
                <p style={{ fontSize: 14, fontWeight: 800, color: col, margin: 0 }}>{val}</p>
              </div>
            ))}
          </div>

          {/* Riesgo por reglas + IA */}
          {riesgo && (
            <div style={{ borderRadius: 12, border: `1px solid ${nivel.border}`, background: nivel.bg,
              padding: '12px 14px', marginBottom: 12 }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8, flexWrap: 'wrap' }}>
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: 13, fontWeight: 800, color: nivel.text }}>
                  <ShieldAlert size={15} color={nivel.color} /> {nivel.label}
                </span>
                <button onClick={analizarIa} disabled={analizando} style={{
                  display: 'inline-flex', alignItems: 'center', gap: 6,
                  background: `linear-gradient(135deg, ${C.violet}, #6D28D9)`, color: '#fff',
                  border: 'none', borderRadius: 8, padding: '6px 12px', fontSize: 12, fontWeight: 700,
                  cursor: analizando ? 'wait' : 'pointer', opacity: analizando ? 0.75 : 1,
                }}>
                  <Sparkles size={12} /> {analizando ? 'Analizando…' : analisis ? 'Analizar de nuevo' : 'Analizar con IA'}
                </button>
              </div>
              <ul style={{ margin: '8px 0 0', paddingLeft: 18 }}>
                {riesgo.motivos?.map((m, i) => (
                  <li key={i} style={{ fontSize: 12, color: '#475569', lineHeight: 1.5 }}>{m}</li>
                ))}
              </ul>
              {riesgo.recomendaciones?.length > 0 && (
                <>
                  <p style={{ fontSize: 11, fontWeight: 700, color: nivel.text, margin: '8px 0 2px', textTransform: 'uppercase', letterSpacing: '0.04em' }}>
                    Recomendaciones
                  </p>
                  <ul style={{ margin: 0, paddingLeft: 18 }}>
                    {riesgo.recomendaciones.map((r, i) => (
                      <li key={i} style={{ fontSize: 12, color: '#475569', lineHeight: 1.5 }}>{r}</li>
                    ))}
                  </ul>
                </>
              )}
              {errorIa && <p style={{ fontSize: 12, color: '#991B1B', margin: '8px 0 0' }}>{errorIa}</p>}
              {analisis && (
                <div style={{ marginTop: 10, background: '#fff', borderRadius: 10, border: '1px solid #DDD6FE', padding: '12px 14px' }}>
                  <p style={{ fontSize: 11, fontWeight: 700, color: C.violet, margin: '0 0 6px', display: 'flex', alignItems: 'center', gap: 5 }}>
                    <Sparkles size={12} /> Análisis de ASOPI AI
                  </p>
                  <TextoIa texto={analisis} />
                  <p style={{ fontSize: 10.5, color: '#94A3B8', margin: '8px 0 0' }}>
                    Orientación generada por IA con los datos registrados. Para diagnósticos y tratamientos consulte al biólogo.
                  </p>
                </div>
              )}
            </div>
          )}

          {/* Historial */}
          {registros.length === 0 ? (
            <div style={{ background: '#F8FAFC', borderRadius: 12, padding: '16px', textAlign: 'center', border: '1px dashed #E2E8F0' }}>
              <p style={{ fontSize: 12.5, color: '#94A3B8', margin: 0 }}>Sin muertes registradas en esta siembra</p>
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {registros.map(m => (
                <div key={m.idMortalidad} style={{
                  borderRadius: 10, padding: '10px 14px', background: '#FFFBFB',
                  border: '1px solid #FEE2E2', borderLeft: `3px solid ${C.red}`,
                  display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10,
                }}>
                  <div style={{ minWidth: 0 }}>
                    <p style={{ fontSize: 12.5, fontWeight: 700, color: '#0F172A', margin: '0 0 2px' }}>
                      {m.cantidad.toLocaleString()} peces · {m.nombreCausa}
                    </p>
                    <p style={{ fontSize: 11, color: '#64748B', margin: 0, display: 'flex', alignItems: 'center', gap: 4, flexWrap: 'wrap' }}>
                      <Calendar size={10} /> {formatFecha(m.fecha)}
                      {m.registradoPor && <span>· {m.registradoPor}</span>}
                    </p>
                    {m.descripcion && <p style={{ fontSize: 11, color: '#64748B', margin: '4px 0 0' }}>{m.descripcion}</p>}
                  </div>
                  {puedeRegistrar && enCurso && (
                    <button onClick={() => eliminar(m)} title="Eliminar registro" style={{
                      border: '1px solid #FECACA', background: '#fff', borderRadius: 8,
                      width: 30, height: 30, display: 'flex', alignItems: 'center', justifyContent: 'center',
                      cursor: 'pointer', color: C.red, flexShrink: 0,
                    }}><Trash2 size={13} /></button>
                  )}
                </div>
              ))}
            </div>
          )}
        </>
      )}

      {modal && (
        <ModalMortalidad
          siembra={siembra} causas={causas} vivos={vivos}
          onClose={() => setModal(false)}
          onGuardado={() => { setModal(false); despuesDeCambio() }}
        />
      )}
    </div>
  )
}
