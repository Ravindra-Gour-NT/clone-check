import React, { createContext, useCallback, useContext, useMemo, useRef, useState } from "react"
import { AppDialog } from "./AppDialog.jsx"
import "./dialog.css"

const DialogContext = createContext(null)

export function DialogProvider({ children }) {
  const [queue, setQueue] = useState([])
  const queueRef = useRef([])
  const nextId = useRef(0)

  const enqueueDialog = useCallback((options) => new Promise((resolve) => {
    const entry = { ...options, id: ++nextId.current, resolve }
    const nextQueue = [...queueRef.current, entry]
    queueRef.current = nextQueue
    setQueue(nextQueue)
  }), [])

  const resolveDialog = useCallback((result) => {
    const [current, ...remaining] = queueRef.current
    if (!current) return

    queueRef.current = remaining
    setQueue(remaining)
    current.resolve(result)
  }, [])

  const alert = useCallback(
    ({ title = "Notice", message, actionLabel } = {}) =>
      enqueueDialog({ type: "alert", title, message, actionLabel }),
    [enqueueDialog]
  )

  const confirm = useCallback(
    ({ title = "Confirm action", message, actionLabel, cancelLabel } = {}) =>
      enqueueDialog({ type: "confirm", title, message, actionLabel, cancelLabel }),
    [enqueueDialog]
  )

  const prompt = useCallback(
    ({ title = "Enter information", message, inputLabel, placeholder, initialValue, actionLabel, cancelLabel } = {}) =>
      enqueueDialog({
        type: "prompt",
        title,
        message,
        inputLabel,
        placeholder,
        initialValue,
        actionLabel,
        cancelLabel,
      }),
    [enqueueDialog]
  )

  const value = useMemo(() => ({ alert, confirm, prompt }), [alert, confirm, prompt])

  return (
    <DialogContext.Provider value={value}>
      {children}
      <AppDialog dialog={queue[0] ?? null} onResolve={resolveDialog} />
    </DialogContext.Provider>
  )
}

export function useDialog() {
  const context = useContext(DialogContext)
  if (!context) {
    throw new Error("useDialog must be used within a DialogProvider")
  }
  return context
}
