import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api'
import { useApi } from '../hooks'
import StockEditor from '../StockEditor'
import { rupees } from '../money'
import { toast } from '../ui'

// "mobile-accessories" -> "Mobile accessories"
const label = (c) => c.charAt(0).toUpperCase() + c.slice(1).replaceAll('-', ' ')
const picture = (p, extra = '') => (
  <span className={`picture ${extra}`}>
    {p.imageUrl ? <img src={p.imageUrl} alt="" loading="lazy" /> : p.category === 'laptops' ? '💻' : '📦'}
  </span>
)
const stars = (p) => p.rating && <span className="stars">★ {Number(p.rating).toFixed(1)}</span>

export default function Shop({ onCart, canBuy }) {
  const [params, setParams] = useSearchParams()
  const [selected, setSelected] = useState(null)
  const [added, setAdded] = useState(null)
  const navigate = useNavigate()

  // Filters live in the address bar, so Back and refresh work.
  const get = (name) => params.get(name) ?? ''
  const page = Number(get('page') || 0)
  const update = (changes) => {
    const next = { ...Object.fromEntries(params), page: '', ...changes }
    setParams(Object.fromEntries(Object.entries(next).filter(([, v]) => v !== '')))
  }

  const query = new URLSearchParams({ page })
  for (const name of ['q', 'category', 'maxPrice', 'sort']) if (get(name)) query.set(name, get(name))

  const { data, reload } = useApi(`/products?${query}`)
  const categories = useApi('/products/categories')

  useEffect(() => {
    if (!selected && !added) return
    const close = (e) => {
      if (e.key === 'Escape') { setSelected(null); setAdded(null) }
    }
    window.addEventListener('keydown', close)
    return () => window.removeEventListener('keydown', close)
  }, [selected, added])

  async function add(product, thenCheckout) {
    try {
      const cart = await api('/cart')
      const current = cart.lines.find((l) => l.productId === product.id)?.quantity ?? 0
      await api(`/cart/${product.id}`, { method: 'PUT', body: { quantity: Math.min(current + 1, 10) } })
      onCart()
      if (thenCheckout) navigate('/cart')
      else if (current >= 10) toast('You can buy at most 10 of one item', 'info')
      else {
        setAdded({ product, quantity: current + 1 })
        toast(`${product.name} added to cart`)
      }
    } catch (e) {
      toast(e.message, 'error')
    }
  }

  const showCategory = (category) => {
    setSelected(null)
    update({ q: '', category })
    window.scrollTo(0, 0)
  }

  return (
    <>
      <header className="hero">
        <h1>Big Winter Sale ❄️</h1>
        <p>Phones, laptops, accessories, fashion, home and more.</p>
      </header>

      <div className="row card">
        <input className="grow" placeholder="Search products" value={get('q')} onChange={(e) => update({ q: e.target.value })} />
        <select aria-label="Category" value={get('category')} onChange={(e) => update({ category: e.target.value })}>
          <option value="">All categories</option>
          {categories.data?.map((c) => <option key={c} value={c}>{label(c)}</option>)}
        </select>
        <input type="number" min="0" placeholder="Max price" value={get('maxPrice')} onChange={(e) => update({ maxPrice: e.target.value })} />
        <select aria-label="Sort" value={get('sort')} onChange={(e) => update({ sort: e.target.value })}>
          <option value="">Featured</option>
          <option value="price_asc">Price: low to high</option>
          <option value="price_desc">Price: high to low</option>
        </select>
      </div>

      <div className="chips">
        <button className={get('category') ? 'secondary' : ''} onClick={() => setParams({})}>All</button>
        {categories.data?.map((c) => (
          <button key={c} className={get('category') === c ? '' : 'secondary'} onClick={() => showCategory(c)}>
            {label(c)}
          </button>
        ))}
      </div>

      {!data && <div className="grid">{[1, 2, 3, 4].map((n) => <div key={n} className="skeleton" />)}</div>}
      {data?.total === 0 && <div className="card empty"><span>🔍</span><h2>Nothing matches</h2><button onClick={() => setParams({})}>Clear filters</button></div>}
      {data && <p className="muted">{data.total} {get('category') ? `results in ${label(get('category'))}` : 'products'}</p>}
      <div className="grid">
        {data?.items.map((p) => (
          <div key={p.id} className="card product">
            <button className="open" onClick={() => setSelected(p)}>
              {picture(p)}
              <strong>{p.name}</strong>
            </button>
            <span className="muted">{p.brand} · {label(p.category)}</span>
            {stars(p)}
            <span className="price">{rupees(p.price)}</span>
            {canBuy
              ? <button disabled={p.stock === 0} onClick={() => add(p)}>{p.stock ? 'Add to cart' : 'Out of stock'}</button>
              : <StockEditor key={p.stock} product={p} onSaved={reload} />}
          </div>
        ))}
      </div>
      {data?.totalPages > 1 && (
        <div className="row">
          <button disabled={page === 0} onClick={() => update({ page: String(page - 1) })}>Previous</button>
          <span>Page {page + 1} of {data.totalPages}</span>
          <button disabled={page + 1 >= data.totalPages} onClick={() => update({ page: String(page + 1) })}>Next</button>
        </div>
      )}

      {added && (
        <div className="overlay" onClick={() => setAdded(null)}>
          <div className="card dialog popup" role="dialog" aria-label="Added to cart" onClick={(e) => e.stopPropagation()}>
            <span className="tick">✓</span>
            <h2>Added to cart</h2>
            {picture(added.product)}
            <p><strong>{added.product.name}</strong></p>
            <p className="price">{rupees(added.product.price)}</p>
            <p className="muted">Quantity in cart: {added.quantity}</p>
            <div className="row center-row">
              <button className="secondary" onClick={() => setAdded(null)}>Continue shopping</button>
              <button onClick={() => navigate('/cart')}>Go to cart →</button>
            </div>
          </div>
        </div>
      )}

      {selected && (
        <div className="overlay" onClick={() => setSelected(null)}>
          <div className="card dialog" role="dialog" aria-label={selected.name} onClick={(e) => e.stopPropagation()}>
            {picture(selected, 'large')}
            <h2>{selected.name}</h2>
            <p className="muted">{selected.brand} · {label(selected.category)} {stars(selected)}</p>
            <ul className="specs">{selected.description.split(' | ').map((line) => <li key={line}>{line}</li>)}</ul>
            <p className="price">{rupees(selected.price)}</p>
            <p className="muted">{selected.stock ? `${selected.stock} in stock` : 'Out of stock'}</p>
            <div className="row">
              {canBuy && <button disabled={!selected.stock} onClick={() => { add(selected); setSelected(null) }}>Add to cart</button>}
              {canBuy && <button disabled={!selected.stock} onClick={() => add(selected, true)}>Buy now</button>}
              <button className="secondary" onClick={() => showCategory(selected.category)}>See all: {label(selected.category)}</button>
              <button className="secondary" onClick={() => setSelected(null)}>Close</button>
            </div>
          </div>
        </div>
      )}
    </>
  )
}
