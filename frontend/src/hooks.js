import { useCallback, useEffect, useState } from 'react'
import { api } from './api'
import { toast } from './ui'

export function useApi(path) {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const reload = useCallback(() => {
    api(path).then((d) => { setData(d); setError('') }).catch((e) => { setError(e.message); toast(e.message, 'error') })
  }, [path])
  useEffect(reload, [reload])
  return { data, error, reload }
}
