import { createSlice, createAsyncThunk } from "@reduxjs/toolkit"
import { loginWithEmail, loginWithGoogle } from "../../service/authApi.js"

export const loginUser = createAsyncThunk(
  "user/login",
  async ({ email, password }, { rejectWithValue }) => {
    const result = await loginWithEmail({ email, password })
    if (!result.success) return rejectWithValue(result.data)
    return result.data
  }
)

export const googleLoginUser = createAsyncThunk(
  "user/googleLogin",
  async ({ googleToken }, { rejectWithValue }) => {
    const result = await loginWithGoogle({ googleToken })
    if (!result.success) return rejectWithValue(result.data)
    return result.data
  }
)

// Helper to read initial state from localStorage safely
const getInitialUserState = () => {
  try {
    const savedUser = localStorage.getItem("user")
    const token = localStorage.getItem("accessToken")
    if (savedUser && token) {
      const parsed = JSON.parse(savedUser)
      return {
        userObj: parsed,
        role: parsed.role || null
      }
    }
  } catch (e) {
    console.error("Failed to parse user from localStorage", e)
  }
  return { userObj: null, role: null }
}
const initialAuth = getInitialUserState()

const initialState = {
  userObj: initialAuth.userObj,
  role: initialAuth.role,
  error: null,
  loading: false,
}

const userSlice = createSlice({
  name: "user",
  initialState,
  reducers: {
    setUser: (state, { payload }) => {
      state.userObj = payload?.userObj ?? payload
      state.role = payload?.role ?? null
      state.error = null
    },
    logout: (state) => {
      state.userObj = null
      state.role = null
      state.error = null
      state.loading = false
      localStorage.removeItem("user")
      localStorage.removeItem("accessToken")
    },
    clearError: (state) => {
      state.error = null
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(loginUser.pending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(loginUser.fulfilled, (state, { payload }) => {
        state.loading = false
        state.error = null
        const data = payload?.data ?? payload
        state.userObj = data?.user ?? data?.userObj ?? data ?? payload
        state.role = data?.role ?? payload?.role ?? null
        localStorage.setItem("user", JSON.stringify(state.userObj))
      })
      .addCase(loginUser.rejected, (state, { payload }) => {
        state.loading = false
        state.error = payload ?? "Login failed"
      })
      .addCase(googleLoginUser.pending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(googleLoginUser.fulfilled, (state, { payload }) => {
        state.loading = false
        state.error = null
        const data = payload?.data ?? payload
        state.userObj = data?.user ?? data?.userObj ?? data
        state.role = data?.role ?? payload?.role ?? null
        localStorage.setItem("user", JSON.stringify(state.userObj))
      })
      .addCase(googleLoginUser.rejected, (state, { payload }) => {
        state.loading = false
        state.error = payload ?? "Google sign-in failed"
      })
  },
})

export const { setUser, logout, clearError } = userSlice.actions
export default userSlice.reducer
