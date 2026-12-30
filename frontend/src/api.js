export async function api(path, method = "GET", body) {
  const token = sessionStorage.getItem("token");
  const headers = { "Content-Type": "application/json" };
  if (token && path != "/login") headers.Authorization = "Bearer " + token;
  const response = await fetch("/api" + path, {
    method,
    headers,
    body: JSON.stringify(body),
  });
  if (response.status === 204) return;
  const data = await response.json().catch(() => null);
  if (response.status === 401 && path != "/login") {
    sessionStorage.removeItem("token");
    window.location.reload();
    throw Error("Session expired");
  }
  if (!response.ok)
    throw Error(
      data?.detail ||
        (response.status === 401
          ? "Check your username and password."
          : "Request failed (" +
            response.status +
            "). Check your input and API connection."),
    );
  return data;
}
