import axios from "axios";

// No global Content-Type: axios picks application/json for objects and multipart/form-data
// (with the correct boundary) for FormData. Forcing JSON here is what broke photo uploads.
const api = axios.create({
  baseURL: "/api",
  withCredentials: true,
  timeout: 20000,
  xsrfCookieName: "XSRF-TOKEN",
  xsrfHeaderName: "X-XSRF-TOKEN",
});

const AUTH_FLOWS = ["/auth/login", "/auth/register", "/auth/me", "/account/forgot-password", "/account/reset-password"];

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const url = error.config?.url || "";
    if (error.response?.status === 401 && !AUTH_FLOWS.some((path) => url.includes(path))) {
      window.dispatchEvent(new CustomEvent("guitarcare:session-expired"));
    }
    return Promise.reject(error);
  }
);

export function getApiError(error) {
  if (error?.response?.data?.message) return error.response.data.message;
  if (error?.code === "ECONNABORTED") return "The server took too long to respond. Please try again.";
  if (error?.response?.status === 413) return "That file is too large. Images must be 5 MB or smaller.";
  if (error?.response?.status === 502 || error?.response?.status === 504 || !error?.response)
    return "Can't reach the GuitarCare server. Check that the backend is running.";
  return "Something went wrong. Please try again.";
}

export function getFieldErrors(error) {
  return error?.response?.data?.fieldErrors || {};
}

export function getFallbackUrl(error) {
  return error?.response?.data?.fallbackUrl || null;
}

export default api;
