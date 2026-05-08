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

const initialState = {
  userObj: null,
  role: null,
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
      })
      .addCase(googleLoginUser.rejected, (state, { payload }) => {
        state.loading = false
        state.error = payload ?? "Google sign-in failed"
      })
  },
})

export const { setUser, logout, clearError } = userSlice.actions
export default userSlice.reducer
