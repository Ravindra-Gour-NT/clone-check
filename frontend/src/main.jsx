import React, { StrictMode, Component } from "react"
import { createRoot } from "react-dom/client"
import { Provider } from "react-redux"
import { Toaster } from "react-hot-toast"
import { store } from "./store/appStore.js"
import { AppRouter } from "./router/AppRouter.jsx"
import "./theme.css"
import "./index.css"
import "./assets/css/custom-css/LoginForm.css"

class ErrorBoundary extends Component {
  state = { hasError: false, error: null }
  static getDerivedStateFromError(error) {
    return { hasError: true, error }
  }
  render() {
    if (this.state.hasError) {
      return (
        <div style={{ padding: "2rem", fontFamily: "sans-serif" }}>
          <h1>Something went wrong</h1>
          <pre style={{ color: "#c00", overflow: "auto" }}>
            {this.state.error?.message ?? String(this.state.error)}
          </pre>
        </div>
      )
    }
    return this.props.children
  }
}

createRoot(document.getElementById("root")).render(
  <StrictMode>
    <ErrorBoundary>
      <Provider store={store}>
        <AppRouter />
        <Toaster position="top-right" />
      </Provider>
    </ErrorBoundary>
  </StrictMode>
)
