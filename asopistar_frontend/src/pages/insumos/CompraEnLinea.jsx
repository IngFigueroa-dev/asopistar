// src/pages/insumos/CompraEnLinea.jsx
// Compra en línea de insumos:
//  - TabComprar: catálogo + carrito del productor. Al confirmar se registra
//    la venta de inmediato (descuenta stock) y queda "por entregar".
//  - TabPedidos: "Mis compras" del productor y "Pedidos en línea" del
//    vendedor de insumos / admin (que los marca entregados).
import { useState } from 'react'
import {
  ShoppingCart, Plus, Minus, Trash2, Search, Truck, CheckCircle,
  ChevronDown, XCircle, Package, ClipboardList,
} from 'lucide-react'

const TIPO_COLORS = {
  ALEVINO:     { bg: '#CCFBF1', color: '#0F766E', label: 'Alevino' },
  CONCENTRADO: { bg: '#FEF3C7', color: '#92400E', label: 'Concentrado' },
  OTRO:        { bg: '#F1F5F9', color: '#475569', label: 'Otro' },
}

const ESTADO_PAGO = {
  PAGADO:    { bg: '#D1FAE5', color: '#065F46', label: 'Pagado' },
  PENDIENTE: { bg: '#FEF3C7', color: '#92400E', label: 'Pago pendiente' },
  CREDITO:   { bg: '#DBEAFE', color: '#1E40AF', label: 'A crédito' },
}

const ESTADO_ENTREGA = {
  POR_ENTREGAR: { bg: '#FFEDD5', color: '#9A3412', label: 'Por entregar' },
  ENTREGADO:    { bg: '#D1FAE5', color: '#065F46', label: 'Entregado' },
}

const inputBase = {
  width: '100%',
  fontSize: 13,
  border: '1.5px solid #E2E8F0',
  borderRadius: 9,
  padding: '8px 12px',
  background: '#FAFAFA',
  color: '#0F172A',
  outline: 'none',
  transition: 'all 0.2s ease',
}

const pesos = (n) => `$${Number(n || 0).toLocaleString('es-CO')}`

/** Cantidad máxima que se puede pedir (el backend trabaja con unidades enteras). */
const maxPedible = (ins) => Math.max(0, Math.floor(Number(ins.stockActual) || 0))

/** Mensaje legible de un error de axios. */
function mensajeError(e, porDefecto) {
  const d = e?.response?.data
  if (!d) return porDefecto
  if (typeof d === 'string') return d
  if (d.mensaje || d.message) return d.mensaje || d.message
  const primero = Object.values(d).find(v => typeof v === 'string')
  return primero || porDefecto
}

function formatFecha(ts) {
  if (!ts) return '—'
  return new Date(ts).toLocaleDateString('es-CO', {
    day: '2-digit', month: '2-digit', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  })
}

function Badge({ estilo, children }) {
  return (
    <span style={{
      fontSize: 11, fontWeight: 600, padding: '3px 10px', borderRadius: 999,
      background: estilo.bg, color: estilo.color, whiteSpace: 'nowrap',
    }}>
      {children ?? estilo.label}
    </span>
  )
}

function Vacio({ icono, titulo, subtitulo }) {
  return (
    <div style={{
      display: 'flex', flexDirection: 'column', alignItems: 'center',
      padding: '48px 20px', background: '#fff', border: '1px solid #F1F5F9',
      borderRadius: 14, textAlign: 'center',
    }}>
      <div style={{
        width: 56, height: 56, borderRadius: 16, marginBottom: 14,
        background: 'linear-gradient(135deg, #CCFBF1, #A5F3FC)',
        display: 'flex', alignItems: 'center', justifyContent: 'center',
      }}>
        {icono}
      </div>
      <p style={{ fontSize: 15, fontWeight: 700, color: '#0F172A', margin: '0 0 6px' }}>{titulo}</p>
      <p style={{ fontSize: 13, color: '#94A3B8', margin: 0, maxWidth: 340, lineHeight: 1.5 }}>{subtitulo}</p>
    </div>
  )
}

// ══════════════════════════════════════════════════════════════
// TAB: COMPRAR (productor)
// ══════════════════════════════════════════════════════════════
export function TabComprar({ insumos, metodosPago, carrito, setCarrito, onComprar, loading }) {
  const [busqueda, setBusqueda]     = useState('')
  const [formaPago, setFormaPago]   = useState('CONTADO')
  const [idMetodo, setIdMetodo]     = useState('')
  const [observacion, setObservacion] = useState('')
  const [confirmar, setConfirmar]   = useState(false)
  const [enviando, setEnviando]     = useState(false)
  const [err, setErr]               = useState(null)

  const disponibles = insumos.filter(i => i.estado === 'ACTIVO')
  const filtrados = disponibles.filter(i =>
    i.nombre.toLowerCase().includes(busqueda.toLowerCase()) ||
    (i.tipo || '').toLowerCase().includes(busqueda.toLowerCase())
  )

  const porId = Object.fromEntries(disponibles.map(i => [i.idInsumo, i]))
  // Si un insumo del carrito ya no está disponible, se muestra aparte
  const lineas = carrito.map(l => ({ ...l, insumo: porId[l.idInsumo] }))
  const total = lineas.reduce((s, l) => s + (l.insumo ? Number(l.insumo.precioUnitario) * l.cantidad : 0), 0)
  const hayInvalidas = lineas.some(l => !l.insumo || l.cantidad > maxPedible(l.insumo) || l.cantidad < 1)
  const faltaMetodo = formaPago === 'CONTADO' && !idMetodo
  const puedeComprar = lineas.length > 0 && !hayInvalidas && !faltaMetodo && !enviando

  const cantidadEnCarrito = (id) => carrito.find(l => l.idInsumo === id)?.cantidad || 0

  const fijarCantidad = (id, cantidad) => {
    setErr(null)
    setCarrito(prev => {
      if (cantidad <= 0) return prev.filter(l => l.idInsumo !== id)
      if (prev.some(l => l.idInsumo === id)) {
        return prev.map(l => l.idInsumo === id ? { ...l, cantidad } : l)
      }
      return [...prev, { idInsumo: id, cantidad }]
    })
  }

  const enviar = async () => {
    setEnviando(true)
    setErr(null)
    try {
      await onComprar({
        formaPago,
        idMetodoPago: formaPago === 'CONTADO' ? Number(idMetodo) : null,
        observacion: observacion.trim() || null,
        items: carrito.map(l => ({ idInsumo: l.idInsumo, cantidad: l.cantidad })),
      })
      setObservacion('')
      setConfirmar(false)
    } catch (e) {
      setErr(mensajeError(e, 'No se pudo registrar la compra. Intente de nuevo.'))
      setConfirmar(false)
    } finally {
      setEnviando(false)
    }
  }

  if (loading) {
    return <p style={{ fontSize: 13, color: '#94A3B8' }}>Cargando productos…</p>
  }

  const metodoElegido = metodosPago.find(m => String(m.idMetodoPago) === String(idMetodo))

  return (
    <div className="ins-compra-layout">
      <style>{`
        .ins-compra-layout { display: grid; grid-template-columns: minmax(0, 1fr) 340px; gap: 20px; align-items: start; }
        .ins-carrito { position: sticky; top: 16px; }
        @media (max-width: 900px) {
          .ins-compra-layout { grid-template-columns: minmax(0, 1fr); }
          .ins-carrito { position: static; }
        }
        .ins-qty-btn { width: 28px; height: 28px; border-radius: 8px; border: 1.5px solid #E2E8F0; background: #fff;
          cursor: pointer; display: flex; align-items: center; justify-content: center; color: #475569; }
        .ins-qty-btn:disabled { opacity: 0.4; cursor: not-allowed; }
        .ins-qty-btn:not(:disabled):hover { border-color: #14B8A6; color: #14B8A6; }
      `}</style>

      {/* ── Catálogo ───────────────────────────────────────── */}
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14, minWidth: 0 }}>
        <div style={{ position: 'relative', maxWidth: 320 }}>
          <Search size={14} color="#94A3B8" aria-hidden style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }} />
          <input
            className="ins-input"
            value={busqueda}
            onChange={e => setBusqueda(e.target.value)}
            placeholder="Buscar producto…"
            style={{ ...inputBase, paddingLeft: 36 }}
          />
        </div>

        {filtrados.length === 0 ? (
          <Vacio
            icono={<Package size={28} color="#14B8A6" />}
            titulo="No hay productos disponibles"
            subtitulo="Cuando la asociación tenga insumos activos los verá aquí para comprarlos."
          />
        ) : (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(230px, 1fr))', gap: 14 }}>
            {filtrados.map((ins, idx) => {
              const tipo = TIPO_COLORS[ins.tipo] || TIPO_COLORS.OTRO
              const max = maxPedible(ins)
              const enCarrito = cantidadEnCarrito(ins.idInsumo)
              const agotado = max === 0
              return (
                <div key={ins.idInsumo} className="ins-card" style={{
                  background: '#fff', border: '1px solid #F1F5F9', borderRadius: 14,
                  padding: '14px 16px', display: 'flex', flexDirection: 'column', gap: 10,
                  animationDelay: `${idx * 0.03}s`, opacity: agotado ? 0.6 : 1,
                }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8, alignItems: 'flex-start' }}>
                    <p style={{ fontSize: 14, fontWeight: 700, color: '#0F172A', margin: 0, lineHeight: 1.3 }}>{ins.nombre}</p>
                    <Badge estilo={tipo} />
                  </div>
                  {ins.descripcion && (
                    <p style={{ fontSize: 12, color: '#64748B', margin: 0, lineHeight: 1.4 }}>{ins.descripcion}</p>
                  )}
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end' }}>
                    <div>
                      <p style={{ fontSize: 18, fontWeight: 900, color: '#0F766E', margin: 0 }}>{pesos(ins.precioUnitario)}</p>
                      <p style={{ fontSize: 11, color: '#94A3B8', margin: '2px 0 0' }}>por {ins.unidadMedida}</p>
                    </div>
                    <p style={{ fontSize: 11, color: agotado ? '#EF4444' : '#64748B', margin: 0, textAlign: 'right' }}>
                      {agotado ? 'Agotado' : `Disponible: ${max.toLocaleString('es-CO')}`}
                    </p>
                  </div>

                  {enCarrito > 0 ? (
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, justifyContent: 'space-between' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                        <button type="button" className="ins-qty-btn" aria-label="Quitar uno"
                          onClick={() => fijarCantidad(ins.idInsumo, enCarrito - 1)}>
                          <Minus size={13} aria-hidden />
                        </button>
                        <input
                          className="ins-input"
                          type="number" min={1} max={max}
                          aria-label={`Cantidad de ${ins.nombre}`}
                          value={enCarrito}
                          onChange={e => fijarCantidad(ins.idInsumo, Math.min(max, Math.max(0, parseInt(e.target.value, 10) || 0)))}
                          style={{ ...inputBase, width: 64, textAlign: 'center', padding: '5px 6px' }}
                        />
                        <button type="button" className="ins-qty-btn" aria-label="Agregar uno"
                          disabled={enCarrito >= max}
                          onClick={() => fijarCantidad(ins.idInsumo, enCarrito + 1)}>
                          <Plus size={13} aria-hidden />
                        </button>
                      </div>
                      <span style={{ fontSize: 12, fontWeight: 700, color: '#0F172A' }}>
                        {pesos(Number(ins.precioUnitario) * enCarrito)}
                      </span>
                    </div>
                  ) : (
                    <button
                      type="button"
                      className="ins-btn-primary"
                      disabled={agotado}
                      onClick={() => fijarCantidad(ins.idInsumo, 1)}
                      style={{ justifyContent: 'center', opacity: agotado ? 0.5 : 1, cursor: agotado ? 'not-allowed' : 'pointer' }}
                    >
                      <ShoppingCart size={14} aria-hidden /> Agregar al carrito
                    </button>
                  )}
                </div>
              )
            })}
          </div>
        )}
      </div>

      {/* ── Carrito ────────────────────────────────────────── */}
      <aside className="ins-carrito" aria-label="Carrito de compra" style={{
        background: '#fff', border: '1px solid #E2E8F0', borderRadius: 16, overflow: 'hidden',
      }}>
        <div style={{ height: 3, background: 'linear-gradient(90deg, #14B8A6, #06B6D4)' }} />
        <div style={{ padding: '16px 18px', display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <ShoppingCart size={16} color="#0F766E" aria-hidden />
            <h2 style={{ fontSize: 15, fontWeight: 800, color: '#0F172A', margin: 0 }}>Su carrito</h2>
            <span style={{ marginLeft: 'auto', fontSize: 12, color: '#94A3B8' }}>
              {lineas.length} producto{lineas.length === 1 ? '' : 's'}
            </span>
          </div>

          {lineas.length === 0 ? (
            <p style={{ fontSize: 13, color: '#94A3B8', margin: 0, lineHeight: 1.5 }}>
              Agregue productos del catálogo. Al confirmar, la compra queda registrada y la recoge en la asociación.
            </p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {lineas.map(l => {
                const invalida = !l.insumo || l.cantidad > maxPedible(l.insumo)
                return (
                  <div key={l.idInsumo} style={{
                    display: 'flex', alignItems: 'center', gap: 8, padding: '8px 10px',
                    background: invalida ? '#FEF2F2' : '#F8FAFC', borderRadius: 10,
                  }}>
                    <div style={{ flex: 1, minWidth: 0 }}>
                      <p style={{ fontSize: 13, fontWeight: 600, color: '#0F172A', margin: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                        {l.insumo ? l.insumo.nombre : `Producto #${l.idInsumo}`}
                      </p>
                      <p style={{ fontSize: 11, color: invalida ? '#B91C1C' : '#64748B', margin: '2px 0 0' }}>
                        {!l.insumo
                          ? 'Ya no está disponible'
                          : invalida
                            ? `Solo hay ${maxPedible(l.insumo)} disponibles`
                            : `${l.cantidad} × ${pesos(l.insumo.precioUnitario)}`}
                      </p>
                    </div>
                    <span style={{ fontSize: 13, fontWeight: 700, color: '#0F172A' }}>
                      {l.insumo ? pesos(Number(l.insumo.precioUnitario) * l.cantidad) : '—'}
                    </span>
                    <button type="button" className="ins-qty-btn" aria-label="Quitar del carrito"
                      onClick={() => fijarCantidad(l.idInsumo, 0)}>
                      <Trash2 size={13} aria-hidden />
                    </button>
                  </div>
                )
              })}
            </div>
          )}

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', borderTop: '1px solid #F1F5F9', paddingTop: 12 }}>
            <span style={{ fontSize: 13, color: '#64748B', fontWeight: 600 }}>Total</span>
            <span style={{ fontSize: 22, fontWeight: 900, color: '#0F172A' }}>{pesos(total)}</span>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
            <label htmlFor="ins-forma-pago" style={{ fontSize: 11, fontWeight: 700, color: '#64748B', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
              ¿Cómo va a pagar?
            </label>
            <select id="ins-forma-pago" className="ins-input" style={inputBase} value={formaPago}
              onChange={e => setFormaPago(e.target.value)}>
              <option value="CONTADO">De contado</option>
              <option value="CREDITO">A crédito (se descuenta de mi próximo pago de pesca)</option>
            </select>
          </div>

          {formaPago === 'CONTADO' && (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              <label htmlFor="ins-metodo" style={{ fontSize: 11, fontWeight: 700, color: '#64748B', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
                Método de pago
              </label>
              <select id="ins-metodo" className="ins-input" style={inputBase} value={idMetodo}
                onChange={e => setIdMetodo(e.target.value)}>
                <option value="">Seleccione…</option>
                {metodosPago.map(m => (
                  <option key={m.idMetodoPago} value={m.idMetodoPago}>{m.nombre}</option>
                ))}
              </select>
            </div>
          )}

          <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
            <label htmlFor="ins-obs" style={{ fontSize: 11, fontWeight: 700, color: '#64748B', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
              Nota para el vendedor (opcional)
            </label>
            <textarea id="ins-obs" className="ins-input" rows={2} maxLength={250}
              value={observacion} onChange={e => setObservacion(e.target.value)}
              placeholder="Ej.: lo recojo el sábado en la mañana"
              style={{ ...inputBase, resize: 'vertical' }} />
          </div>

          {err && (
            <div role="alert" style={{ display: 'flex', gap: 8, padding: '10px 12px', background: '#FEF2F2', border: '1px solid #FECACA', borderRadius: 10, fontSize: 12, color: '#991B1B' }}>
              <XCircle size={14} aria-hidden style={{ flexShrink: 0, marginTop: 1 }} /> {err}
            </div>
          )}

          <button
            type="button"
            className="ins-btn-primary"
            disabled={!puedeComprar}
            onClick={() => setConfirmar(true)}
            style={{ justifyContent: 'center', padding: '11px 18px', opacity: puedeComprar ? 1 : 0.5, cursor: puedeComprar ? 'pointer' : 'not-allowed' }}
          >
            <CheckCircle size={15} aria-hidden /> Comprar
          </button>
          <p style={{ fontSize: 11, color: '#94A3B8', margin: 0, lineHeight: 1.5 }}>
            Al comprar, los productos quedan separados a su nombre. El pago se registra en la oficina de la asociación.
          </p>
        </div>
      </aside>

      {confirmar && (
        <div style={{
          position: 'fixed', inset: 0, zIndex: 50, display: 'flex', alignItems: 'center', justifyContent: 'center',
          padding: 16, background: 'rgba(15,23,42,0.45)', backdropFilter: 'blur(4px)',
        }}>
          <div role="dialog" aria-modal="true" aria-labelledby="ins-confirmar-titulo" style={{
            background: '#fff', borderRadius: 20, padding: 24, maxWidth: 440, width: '100%',
            animation: 'ins-modal-in 0.2s ease both', boxShadow: '0 20px 60px rgba(0,0,0,0.18)',
          }}>
            <h2 id="ins-confirmar-titulo" style={{ fontSize: 16, fontWeight: 800, color: '#0F172A', margin: '0 0 12px' }}>
              Confirmar compra
            </h2>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 4, marginBottom: 12 }}>
              {lineas.map(l => (
                <div key={l.idInsumo} style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, color: '#334155' }}>
                  <span>{l.cantidad} × {l.insumo?.nombre}</span>
                  <span style={{ fontWeight: 600 }}>{pesos(Number(l.insumo?.precioUnitario) * l.cantidad)}</span>
                </div>
              ))}
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 15, fontWeight: 800, color: '#0F172A', borderTop: '1px solid #F1F5F9', paddingTop: 10 }}>
              <span>Total</span><span>{pesos(total)}</span>
            </div>
            <p style={{ fontSize: 12, color: '#64748B', margin: '12px 0 18px', lineHeight: 1.5 }}>
              {formaPago === 'CREDITO'
                ? 'Queda a crédito: la asociación lo descontará de su próximo pago.'
                : `Pagará de contado por ${metodoElegido?.nombre || '—'}. El pago queda pendiente hasta que la oficina lo registre.`}
            </p>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
              <button type="button" className="ins-btn-outline" onClick={() => setConfirmar(false)} disabled={enviando}>
                Volver
              </button>
              <button type="button" className="ins-btn-primary" onClick={enviar} disabled={enviando}
                style={{ opacity: enviando ? 0.6 : 1 }}>
                {enviando ? 'Registrando…' : 'Confirmar compra'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}

// ══════════════════════════════════════════════════════════════
// TAB: PEDIDOS (productor: "Mis compras"; vendedor/admin: "Pedidos en línea")
// ══════════════════════════════════════════════════════════════
export function TabPedidos({ pedidos, esProductor, onEntregar, loading }) {
  const [filtro, setFiltro]       = useState('POR_ENTREGAR')
  const [busqueda, setBusqueda]   = useState('')
  const [expandido, setExpandido] = useState(null)
  const [entregando, setEntregando] = useState(null)
  const [aConfirmar, setAConfirmar] = useState(null)
  const [err, setErr]             = useState(null)

  const conteo = {
    POR_ENTREGAR: pedidos.filter(p => p.estado === 'POR_ENTREGAR').length,
    ENTREGADO:    pedidos.filter(p => p.estado === 'ENTREGADO').length,
    TODOS:        pedidos.length,
  }
  const texto = busqueda.toLowerCase()
  const filtrados = pedidos
    .filter(p => filtro === 'TODOS' || p.estado === filtro)
    .filter(p => !texto ||
      (p.nombreProductor || '').toLowerCase().includes(texto) ||
      String(p.idPedidoInsumo).includes(texto))

  const entregar = async (p) => {
    setEntregando(p.idPedidoInsumo)
    setErr(null)
    try {
      await onEntregar(p.idPedidoInsumo)
      setAConfirmar(null)
    } catch (e) {
      setErr(mensajeError(e, 'No se pudo marcar como entregado.'))
      setAConfirmar(null)
    } finally {
      setEntregando(null)
    }
  }

  if (loading) return <p style={{ fontSize: 13, color: '#94A3B8' }}>Cargando pedidos…</p>

  const FILTROS = [
    { id: 'POR_ENTREGAR', label: 'Por entregar' },
    { id: 'ENTREGADO',    label: 'Entregados' },
    { id: 'TODOS',        label: 'Todos' },
  ]

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
        <div role="group" aria-label="Filtrar por estado" style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
          {FILTROS.map(f => {
            const activo = filtro === f.id
            return (
              <button key={f.id} type="button" onClick={() => setFiltro(f.id)} aria-pressed={activo}
                style={{
                  fontSize: 12, fontWeight: activo ? 700 : 500, padding: '6px 12px', borderRadius: 999,
                  border: `1.5px solid ${activo ? '#14B8A6' : '#E2E8F0'}`,
                  background: activo ? '#F0FDFA' : '#fff', color: activo ? '#0F766E' : '#64748B', cursor: 'pointer',
                }}>
                {f.label} ({conteo[f.id]})
              </button>
            )
          })}
        </div>
        {!esProductor && (
          <div style={{ position: 'relative', width: 260, maxWidth: '100%' }}>
            <Search size={14} color="#94A3B8" aria-hidden style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }} />
            <input className="ins-input" value={busqueda} onChange={e => setBusqueda(e.target.value)}
              placeholder="Buscar por productor o número…" style={{ ...inputBase, paddingLeft: 36 }} />
          </div>
        )}
      </div>

      {err && (
        <div role="alert" style={{ display: 'flex', gap: 8, padding: '10px 12px', background: '#FEF2F2', border: '1px solid #FECACA', borderRadius: 10, fontSize: 13, color: '#991B1B' }}>
          <XCircle size={15} aria-hidden /> {err}
        </div>
      )}

      {filtrados.length === 0 ? (
        <Vacio
          icono={esProductor ? <ClipboardList size={28} color="#14B8A6" /> : <Truck size={28} color="#14B8A6" />}
          titulo={filtro === 'POR_ENTREGAR'
            ? (esProductor ? 'No tiene compras por recoger' : 'No hay pedidos por entregar')
            : 'No hay pedidos para mostrar'}
          subtitulo={esProductor
            ? 'Sus compras en línea aparecerán aquí con el estado de entrega y de pago.'
            : 'Las compras que hagan los productores desde la app aparecerán aquí.'}
        />
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          {filtrados.map((p, idx) => {
            const entrega = ESTADO_ENTREGA[p.estado] || ESTADO_ENTREGA.POR_ENTREGAR
            const pago = ESTADO_PAGO[p.estadoPagado] || ESTADO_PAGO.PENDIENTE
            const abierto = expandido === p.idPedidoInsumo
            return (
              <div key={p.idPedidoInsumo} className="ins-card" style={{
                background: '#fff', border: '1px solid #F1F5F9', borderRadius: 14, overflow: 'hidden',
                animationDelay: `${idx * 0.04}s`,
              }}>
                <div style={{ height: 3, background: p.estado === 'ENTREGADO'
                  ? 'linear-gradient(90deg, #10B981, #14B8A6)'
                  : 'linear-gradient(90deg, #F97316, #F59E0B)' }} />
                <div style={{ padding: '14px 18px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
                    <div style={{ flex: 1, minWidth: 180 }}>
                      <p style={{ fontSize: 14, fontWeight: 700, color: '#0F172A', margin: 0 }}>
                        {esProductor ? `Compra #${p.idPedidoInsumo}` : p.nombreProductor}
                      </p>
                      <p style={{ fontSize: 11, color: '#94A3B8', margin: '2px 0 0' }}>
                        {esProductor ? '' : `Pedido #${p.idPedidoInsumo} · `}
                        {formatFecha(p.fechaPedido)}
                        {!esProductor && p.telefonoProductor ? ` · Tel. ${p.telefonoProductor}` : ''}
                      </p>
                    </div>
                    <div style={{ textAlign: 'right' }}>
                      <p style={{ fontSize: 18, fontWeight: 900, color: '#0F172A', margin: 0 }}>{pesos(p.total)}</p>
                      <p style={{ fontSize: 11, color: '#94A3B8', margin: '2px 0 0' }}>
                        {p.formaPago === 'CREDITO' ? 'A crédito' : `Contado · ${p.nombreMetodoPago || '—'}`}
                      </p>
                    </div>
                    <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 4 }}>
                      <Badge estilo={entrega} />
                      <Badge estilo={pago} />
                    </div>
                    <button type="button" aria-label={abierto ? 'Ocultar detalle' : 'Ver detalle'} aria-expanded={abierto}
                      onClick={() => setExpandido(abierto ? null : p.idPedidoInsumo)}
                      style={{
                        width: 30, height: 30, borderRadius: 8, border: '1.5px solid #E2E8F0',
                        background: abierto ? '#F0FDFA' : '#fff', cursor: 'pointer',
                        display: 'flex', alignItems: 'center', justifyContent: 'center',
                        color: abierto ? '#14B8A6' : '#94A3B8',
                      }}>
                      <ChevronDown size={14} aria-hidden style={{ transform: abierto ? 'rotate(180deg)' : 'none', transition: 'transform 0.2s ease' }} />
                    </button>
                  </div>

                  {p.observacion && (
                    <p style={{ fontSize: 12, color: '#475569', margin: '10px 0 0', background: '#F8FAFC', borderRadius: 8, padding: '6px 10px' }}>
                      Nota: {p.observacion}
                    </p>
                  )}

                  {abierto && (
                    <div style={{ marginTop: 12, borderTop: '1px solid #F1F5F9', paddingTop: 10, display: 'flex', flexDirection: 'column', gap: 6 }}>
                      {(p.items || []).map((it, i) => (
                        <div key={i} style={{ display: 'flex', gap: 10, alignItems: 'center', background: '#FAFBFC', borderRadius: 8, padding: '7px 12px', flexWrap: 'wrap' }}>
                          <span style={{ flex: 1, fontSize: 13, fontWeight: 600, color: '#0F172A' }}>{it.nombreInsumo}</span>
                          <span style={{ fontSize: 12, color: '#64748B' }}>{it.cantidad} {it.unidadMedida}</span>
                          <span style={{ fontSize: 12, color: '#64748B' }}>{pesos(it.precioUnitario)}/u</span>
                          <span style={{ fontSize: 13, fontWeight: 700, color: '#0F172A', minWidth: 80, textAlign: 'right' }}>{pesos(it.subtotal)}</span>
                        </div>
                      ))}
                      {p.estado === 'ENTREGADO' && (
                        <p style={{ fontSize: 12, color: '#065F46', margin: '4px 0 0' }}>
                          Entregado el {formatFecha(p.fechaEntrega)}{p.nombreUsuarioEntrega ? ` por ${p.nombreUsuarioEntrega}` : ''}.
                        </p>
                      )}
                      {esProductor && p.estado === 'POR_ENTREGAR' && (
                        <p style={{ fontSize: 12, color: '#9A3412', margin: '4px 0 0' }}>
                          Sus productos están separados. Recójalos en la asociación.
                        </p>
                      )}
                    </div>
                  )}

                  {onEntregar && p.estado === 'POR_ENTREGAR' && (
                    <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: 12 }}>
                      <button type="button" className="ins-btn-primary"
                        disabled={entregando === p.idPedidoInsumo}
                        onClick={() => setAConfirmar(p)}>
                        <Truck size={14} aria-hidden /> Marcar entregado
                      </button>
                    </div>
                  )}
                </div>
              </div>
            )
          })}
        </div>
      )}

      {aConfirmar && (
        <div style={{
          position: 'fixed', inset: 0, zIndex: 50, display: 'flex', alignItems: 'center', justifyContent: 'center',
          padding: 16, background: 'rgba(15,23,42,0.45)', backdropFilter: 'blur(4px)',
        }}>
          <div role="dialog" aria-modal="true" style={{
            background: '#fff', borderRadius: 20, padding: 24, maxWidth: 420, width: '100%',
            animation: 'ins-modal-in 0.2s ease both', boxShadow: '0 20px 60px rgba(0,0,0,0.18)',
          }}>
            <p style={{ fontSize: 15, fontWeight: 800, color: '#0F172A', margin: '0 0 8px' }}>¿Entregar el pedido #{aConfirmar.idPedidoInsumo}?</p>
            <p style={{ fontSize: 13, color: '#64748B', margin: '0 0 18px', lineHeight: 1.5 }}>
              Confirme que {aConfirmar.nombreProductor} recibió los productos. El pago no cambia: si está pendiente, se registra aparte en Ventas.
            </p>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
              <button type="button" className="ins-btn-outline" onClick={() => setAConfirmar(null)}>Volver</button>
              <button type="button" className="ins-btn-primary" disabled={entregando !== null}
                onClick={() => entregar(aConfirmar)}>
                {entregando !== null ? 'Guardando…' : 'Sí, entregado'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
