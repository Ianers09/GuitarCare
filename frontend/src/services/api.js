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
  const status = error?.response?.status;
  if (error?.response?.data?.message) return error.response.data.message;
  if (error?.code === "ECONNABORTED") return "The server is taking too long to respond. Please try again.";
  // No response, or a proxy/gateway error without our JSON body: the API is not reachable.
  if (!error?.response || [500, 502, 503, 504].includes(status))
    return "Can't connect to GuitarCare right now. Please try again in a moment.";
  if (status === 401) return "Invalid email or password.";
  if (status === 403) return "You don't have permission to do that.";
  if (status === 404) return "We couldn't find what you were looking for.";
  if (status === 413) return "That file is too large. Images must be 5 MB or smaller.";
  if (status === 429) return "Too many attempts. Please wait a moment and try again.";
  return "We couldn't complete that request. Please try again.";
}

export function getApiCode(error) {
  return error?.response?.data?.code || null;
}

export function getFieldErrors(error) {
  return error?.response?.data?.fieldErrors || {};
}

export function getFallbackUrl(error) {
  return error?.response?.data?.fallbackUrl || null;
}

export default api;
