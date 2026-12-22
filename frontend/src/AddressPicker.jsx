import { useEffect, useRef, useState } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { toast } from './ui'

const nominatim = 'https://nominatim.openstreetmap.org'

// [key, label, extra input settings]
const fields = [
  ['name', 'Full name', { required: true, maxLength: 60, autoComplete: 'name' }],
  ['phone', 'Mobile number (10 digits)', { required: true, type: 'tel', inputMode: 'numeric', pattern: '[6-9][0-9]{9}', maxLength: 10, title: '10-digit Indian mobile number' }],
  ['flat', 'Flat / house no., building', { required: true, maxLength: 80 }],
  ['street', 'Street / area', { required: true, maxLength: 120 }],
  ['landmark', 'Landmark (optional)', { maxLength: 80 }],
  ['city', 'City', { required: true, maxLength: 50 }],
  ['state', 'State', { required: true, maxLength: 50 }],
  ['pin', 'PIN code', { required: true, inputMode: 'numeric', pattern: '[1-9][0-9]{5}', maxLength: 6, title: '6-digit PIN code' }],
]

// Turns an OpenStreetMap result into the area fields. Name, phone and flat are left to the customer.
const fromMap = (a = {}) => ({
  street: [a.road, a.neighbourhood, a.suburb].filter(Boolean).join(', ').slice(0, 120),
  landmark: (a.amenity || a.shop || a.building || '').slice(0, 80),
  city: (a.city || a.town || a.village || a.county || '').slice(0, 50),
  state: (a.state || '').slice(0, 50),
  pin: (a.postcode || '').replace(/\D/g, '').slice(0, 6),
})

/** Click the map, search, or use the device location to fill the fields. All of them stay editable. */
export default function AddressPicker() {
  const box = useRef(null)
  const map = useRef(null)
  const pin = useRef(null)
  const latest = useRef(0)
  const [form, setForm] = useState(Object.fromEntries(fields.map(([key]) => [key, ''])))
  const fill = (found) => setForm((old) => ({ ...old, ...fromMap(found) }))
  // One line for the person, one for the place. The order stores them together.
  const address = `${form.name}, Phone: ${form.phone}\n` + [form.flat, form.street,
    form.landmark && `Landmark: ${form.landmark}`, form.city, `${form.state} - ${form.pin}`].filter(Boolean).join(', ')
  const [search, setSearch] = useState('')

  function place(lat, lng) {
    pin.current?.remove()
    pin.current = L.circleMarker([lat, lng], { radius: 10, color: '#0284c7', fillOpacity: 0.8 }).addTo(map.current)
  }

  async function choose(lat, lng) {
    place(lat, lng)
    const request = ++latest.current
    try {
      const res = await fetch(`${nominatim}/reverse?format=jsonv2&lat=${lat}&lon=${lng}`)
      const found = await res.json()
      if (request !== latest.current) return // a newer click has replaced this one
      if (!found.address) throw new Error()
      fill(found.address)
    } catch {
      toast('Could not find an address there. Please type it.', 'error')
    }
  }

  useEffect(() => {
    map.current = L.map(box.current).setView([12.9716, 77.5946], 12) // Bengaluru
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
    }).addTo(map.current)
    map.current.on('click', (e) => choose(e.latlng.lat, e.latlng.lng))
    return () => map.current.remove()
  }, [])

  function locate() {
    if (!navigator.geolocation) return toast('Location is not available in this browser', 'error')
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        map.current.setView([coords.latitude, coords.longitude], 17)
        choose(coords.latitude, coords.longitude)
      },
      () => toast('Allow location access, or click your place on the map', 'error'),
      { enableHighAccuracy: true, timeout: 10000 },
    )
  }

  async function find() {
    if (!search.trim()) return
    try {
      const res = await fetch(`${nominatim}/search?format=jsonv2&addressdetails=1&limit=1&q=${encodeURIComponent(search)}`)
      const [hit] = await res.json()
      if (!hit) return toast('No place found. Try a nearby landmark.', 'info')
      map.current.setView([hit.lat, hit.lon], 16)
      place(hit.lat, hit.lon)
      latest.current++
      fill(hit.address)
    } catch {
      toast('Search is unavailable right now', 'error')
    }
  }

  return (
    <>
      <div className="row">
        <input className="grow" placeholder="Search area or landmark" value={search}
               onChange={(e) => setSearch(e.target.value)}
               onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); find() } }} />
        <button type="button" className="secondary" onClick={find}>Search</button>
        <button type="button" onClick={locate}>📍 Use my location</button>
      </div>
      <div className="map" ref={box} />
      <div className="fields">
        {fields.map(([key, label, settings]) => (
          <label key={key}>
            {label}
            <input {...settings} value={form[key]} onChange={(e) => setForm({ ...form, [key]: e.target.value })} />
          </label>
        ))}
      </div>
      <input type="hidden" name="address" value={address} />
    </>
  )
}
