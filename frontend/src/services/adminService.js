import api from "./api";

const data = (r) => r.data;

const adminService = {
  listUsers: ({ page = 0, size = 10, q = "" } = {}) =>
    api.get("/admin/users", { params: { page, size, ...(q ? { q } : {}) } }).then(data),
  stats: () => api.get("/admin/users/stats").then(data),
  createUser: (payload) => api.post("/admin/users", payload).then(data),
  updateUser: (id, payload) => api.put(`/admin/users/${id}`, payload).then(data),
  deleteUser: (id) => api.delete(`/admin/users/${id}`),
};

export default adminService;
