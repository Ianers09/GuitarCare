import api from "./api";

const data = (r) => r.data;

const guitarService = {
  dashboard: () => api.get("/dashboard").then(data),

  listGuitars: ({ page = 0, size = 9, q = "" } = {}) =>
    api.get("/guitars", { params: { page, size, ...(q ? { q } : {}) } }).then(data),
  guitarOptions: () => api.get("/guitars/options").then(data),
  getGuitar: (id) => api.get(`/guitars/${id}`).then(data),
  createGuitar: (payload) => api.post("/guitars", payload).then(data),
  updateGuitar: (id, payload) => api.put(`/guitars/${id}`, payload).then(data),
  deleteGuitar: (id) => api.delete(`/guitars/${id}`),

  history: (guitarId, { page = 0, size = 8 } = {}) =>
    api.get(`/guitars/${guitarId}/maintenance`, { params: { page, size } }).then(data),
  allRecords: ({ page = 0, size = 10 } = {}) => api.get("/maintenance", { params: { page, size } }).then(data),
  createRecord: (guitarId, payload) => api.post(`/guitars/${guitarId}/maintenance`, payload).then(data),
  updateRecord: (id, payload) => api.put(`/maintenance/${id}`, payload).then(data),
  deleteRecord: (id) => api.delete(`/maintenance/${id}`),

  listSchedules: ({ status, guitarId, page = 0, size = 10 } = {}) =>
    api.get("/schedules", { params: { page, size, ...(status ? { status } : {}), ...(guitarId ? { guitarId } : {}) } }).then(data),
  createSchedule: (guitarId, payload) => api.post(`/guitars/${guitarId}/schedules`, payload).then(data),
  updateSchedule: (id, payload) => api.put(`/schedules/${id}`, payload).then(data),
  setScheduleStatus: (id, status) => api.patch(`/schedules/${id}/status`, { status }).then(data),
  deleteSchedule: (id) => api.delete(`/schedules/${id}`),

  calendarStatus: () => api.get("/integrations/google-calendar/status").then(data),
  connectCalendar: () => api.post("/integrations/google-calendar/connect").then(data),
  disconnectCalendar: () => api.delete("/integrations/google-calendar"),
  syncToCalendar: (scheduleId) => api.post(`/schedules/${scheduleId}/calendar`).then(data),
  calendarLink: (scheduleId) => api.get(`/schedules/${scheduleId}/calendar-link`).then(data),

  uploadImage: (file, onProgress) => {
    const form = new FormData();
    form.append("file", file);
    return api.post("/uploads/image", form, {
      timeout: 60000,
      onUploadProgress: (e) => e.total && onProgress?.(Math.round((e.loaded / e.total) * 100)),
    }).then(data);
  },
};

export const GUITAR_TYPES = ["Electric", "Acoustic", "Classical", "Bass", "Other"];
export const ACTIVITY_TYPES = ["String replacement", "Cleaning", "Fretboard maintenance", "Setup", "Repair", "Other"];

export default guitarService;
