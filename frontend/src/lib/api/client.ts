const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api'

export interface ApiErrorPayload {
  timestamp?: string
  status?: number
  error?: string
  message?: string
  path?: string
  fieldErrors?: Record<string, string>
}

export class ApiError extends Error {
  readonly status: number
  readonly payload?: ApiErrorPayload

  constructor(status: number, message: string, payload?: ApiErrorPayload) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.payload = payload
  }
}

const UNSAFE_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE'])

let csrfHeaderName = 'X-XSRF-TOKEN'

function readCookie(name: string): string | null {
  const prefix = `${name}=`
  for (const part of document.cookie.split(';')) {
    const trimmed = part.trim()
    if (trimmed.startsWith(prefix)) {
      return decodeURIComponent(trimmed.slice(prefix.length))
    }
  }
  return null
}

async function ensureCsrfToken(): Promise<string> {
  const existing = readCookie('XSRF-TOKEN')
  if (existing) {
    return existing
  }

  let response: Response
  try {
    response = await fetch(`${API_BASE_URL}/auth/csrf`, {
      credentials: 'include',
      headers: { Accept: 'application/json' },
    })
  } catch {
    throw new ApiError(0, 'Could not reach the server. Check your connection and try again.')
  }
  if (!response.ok) {
    throw new ApiError(response.status, 'Could not start a secure session. Reload the page and try again.')
  }
  const payload = (await response.json()) as { token?: string; headerName?: string }
  if (payload.headerName) {
    csrfHeaderName = payload.headerName
  }
  return readCookie('XSRF-TOKEN') ?? payload.token ?? ''
}

async function parseError(response: Response): Promise<ApiErrorPayload | undefined> {
  try {
    return (await response.json()) as ApiErrorPayload
  } catch {
    return undefined
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const method = (init?.method ?? 'GET').toUpperCase()
  const headers = new Headers(init?.headers)
  headers.set('Accept', 'application/json')

  if (init?.body !== undefined && !(init.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  if (UNSAFE_METHODS.has(method)) {
    const token = await ensureCsrfToken()
    if (token) {
      headers.set(csrfHeaderName, token)
    }
  }

  let response: Response
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      method,
      headers,
      credentials: 'include',
    })
  } catch {
    throw new ApiError(0, 'Could not reach the server. Check your connection and try again.')
  }

  if (!response.ok) {
    const payload = await parseError(response)
    const message = payload?.message ?? `Request failed with status ${response.status}.`
    if (response.status === 401 && !path.startsWith('/auth/login') && !path.startsWith('/auth/me')) {
      window.dispatchEvent(new Event('ccmms:unauthorized'))
    }
    throw new ApiError(response.status, message, payload)
  }

  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

export function apiGet<T>(path: string): Promise<T> {
  return request<T>(path)
}

function send<T>(method: string, path: string, body?: unknown): Promise<T> {
  return request<T>(path, {
    method,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

export function apiPost<T>(path: string, body?: unknown): Promise<T> {
  return send<T>('POST', path, body)
}

function sendForm<T>(method: string, path: string, formData: FormData): Promise<T> {
  return request<T>(path, {
    method,
    body: formData,
  })
}

export function apiPostForm<T>(path: string, formData: FormData): Promise<T> {
  return sendForm<T>('POST', path, formData)
}

export function apiPutForm<T>(path: string, formData: FormData): Promise<T> {
  return sendForm<T>('PUT', path, formData)
}

export async function apiDownload(path: string, fallbackFilename: string): Promise<void> {
  let response: Response
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      credentials: 'include',
    })
  } catch {
    throw new ApiError(0, 'Could not reach the server. Check your connection and try again.')
  }
  if (!response.ok) {
    const payload = await parseError(response)
    const message = payload?.message ?? `Download failed with status ${response.status}.`
    if (response.status === 401) {
      window.dispatchEvent(new Event('ccmms:unauthorized'))
    }
    throw new ApiError(response.status, message, payload)
  }
  const blob = await response.blob()
  const disposition = response.headers.get('Content-Disposition') ?? ''
  const match = /filename="([^"]+)"/i.exec(disposition)
  const filename = match?.[1] ?? fallbackFilename
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

export function apiPut<T>(path: string, body?: unknown): Promise<T> {
  return send<T>('PUT', path, body)
}

export function apiPatch<T>(path: string, body?: unknown): Promise<T> {
  return send<T>('PATCH', path, body)
}

export function apiDelete<T>(path: string): Promise<T> {
  return send<T>('DELETE', path)
}

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    const fieldErrors = error.payload?.fieldErrors
    if (fieldErrors && Object.keys(fieldErrors).length > 0) {
      return `${error.message}: ${Object.values(fieldErrors).join(' ')}`
    }
    return error.message
  }
  if (error instanceof Error) {
    return error.message
  }
  return 'Something went wrong. Try again.'
}
