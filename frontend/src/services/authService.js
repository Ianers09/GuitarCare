import api from "./api";

const authService = {
  csrf: () => api.get("/csrf").then((r) => r.data),
  register: (payload) => api.post("/auth/register", payload).then((r) => r.data),
  login: (payload) => api.post("/auth/login", payload).then((r) => r.data),
  me: () => api.get("/auth/me").then((r) => r.data),
  verifyEmail: (payload) => api.post("/auth/verify-email", payload).then((r) => r.data),
  resendCode: (email) => api.post("/auth/resend-code", { email }).then((r) => r.data),
  logout: () => api.post("/auth/logout").then((r) => r.data),
  profile: () => api.get("/account/profile").then((r) => r.data),
  updateProfile: (payload) => api.put("/account/profile", payload).then((r) => r.data),
  updateAvatar: (avatarUrl) => api.put("/account/avatar", { avatarUrl }).then((r) => r.data),
  changePassword: (payload) => api.post("/account/change-password", payload).then((r) => r.data),
  forgotPassword: (payload) => api.post("/account/forgot-password", payload).then((r) => r.data),
  resetPassword: (payload) => api.post("/account/reset-password", payload).then((r) => r.data),
};

export default authService;
