import "@fontsource-variable/inter";
import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import {
  Boxes,
  Package,
  ChartNoAxesCombined,
  TriangleAlert,
  Layers,
  LogOut,
  Plus,
  Search,
  ArrowUpRight,
  ArrowDownLeft,
  ArrowLeftRight,
  Sparkles,
  Headphones,
  Keyboard,
  Mouse,
  Speaker,
  Plug,
  Mic,
  Lamp,
  Monitor,
  SquarePen,
  Archive,
  ChevronRight,
  RefreshCw,
} from "lucide-react";
const Demand = React.lazy(() => import("./Demand"));
import Actions from "./Actions";
import { api } from "./api";
import { summary } from "./metrics";
import "./style.css";

const fmt = (n) => n.toLocaleString("en-US");
function Brand() {
  return (
    <div className="brand">
      <i>
        <Boxes size={23} />
      </i>
      StockPilot
    </div>
  );
}

function Login({ enter }) {
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  async function signIn(e) {
    e.preventDefault();
    setBusy(true);
    try {
      const result = await api(
        "/login",
        "POST",
        Object.fromEntries(new FormData(e.target)),
      );
      sessionStorage.setItem("token", result.token);
      enter();
    } catch (e) {
      setError(e.message);
      setBusy(false);
    }
  }
  return (
    <main className="login">
      <div className="panel">
        <Brand />
        <h1>Sign in</h1>
        <p>Manage stock and plan your next order.</p>
        <form onSubmit={signIn}>
          <label>
            Username
            <input
              name="username"
              autoComplete="username"
              defaultValue="admin"
              required
            />
          </label>
          <label>
            Password
            <input
              name="password"
              type="password"
              autoComplete="current-password"
              required
            />
          </label>
          {error && <p role="alert">{error}</p>}
          <button className="primary" disabled={busy}>
            {busy ? "Signing in…" : "Sign in"}
            <ArrowUpRight size={17} />
          </button>
        </form>
      </div>
    </main>
  );
}

function Item({ p }) {
  const Graphic =
    {
      "AU-101": Headphones,
      "KB-204": Keyboard,
      "MS-408": Mouse,
      "AU-504": Speaker,
      "AC-312": Plug,
      "AU-920": Mic,
      "DP-816": Lamp,
      "AC-620": Monitor,
    }[p.sku] || Package;
  return (
    <div className="item">
      <i>
        <Graphic size={18} />
      </i>
      <div>
        <b>{p.name}</b>
        <small>{p.sku}</small>
      </div>
    </div>
  );
}
function Stats({ products, stats, horizon }) {
  const cards = [
    [Layers, "Active products", products.length, "blue"],
    [Package, "Units on hand", stats.stock, "mint"],
    [ChartNoAxesCombined, horizon + "-day demand", stats.demand, "purple"],
    [TriangleAlert, "Products to reorder", stats.orders.length, "amber"],
  ];
  return (
    <div className="stats">
      {cards.map(([Icon, label, value, color]) => (
        <section key={label} className="panel metric">
          <div>
            <span>{label}</span>
            <strong>{fmt(value)}</strong>
          </div>
          <i className={color}>
            <Icon size={21} />
          </i>
        </section>
      ))}
    </div>
  );
}
function Queue({ orders, open, show }) {
  return (
    <section className="panel queue">
      <div className="sectionTitle">
        <h2>Reorder alerts</h2>
        {orders.length > 0 && (
          <button className="link" onClick={show}>
            View all <ChevronRight size={15} />
          </button>
        )}
      </div>
      <p>Suggested units to order</p>
      {orders.slice(0, 4).map((p) => (
        <button className="order" key={p.id} onClick={() => open("advice", p)}>
          <Item p={p} />
          <span>+{fmt(p.forecast.reorder)}</span>
          <ChevronRight size={15} />
        </button>
      ))}
      {!orders.length && <p className="empty">No products need reordering.</p>}
    </section>
  );
}
function Catalog({ data, open, filter, setFilter }) {
  const [search, setSearch] = useState("");
  const rows = data.products.filter(
    (p) =>
      (p.name + " " + p.sku + " " + p.category)
        .toLowerCase()
        .includes(search.toLowerCase()) &&
      (filter === "All products" ||
        (filter === "Needs reorder"
          ? p.forecast.reorder > 0
          : p.forecast.status === filter)),
  );
  return (
    <section className="panel list">
      <div className="sectionTitle">
        <h2>Products</h2>
        <div className="tools">
          <label className="search">
            <Search size={17} />
            <input
              aria-label="Search products"
              placeholder="Search products or SKU"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </label>
          <select
            aria-label="Filter products"
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
          >
            {[
              "All products",
              "Needs reorder",
              "Low stock",
              "Out of stock",
              "Healthy",
              "New",
            ].map((v) => (
              <option key={v}>{v}</option>
            ))}
          </select>
        </div>
      </div>
      <div className="scroll">
        <table>
          <thead>
            <tr>
              {[
                "Product",
                "Category",
                "On hand",
                "Safety stock",
                data.horizon + "-day demand",
                "Status",
                "Actions",
              ].map((x) => (
                <th key={x}>{x}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((p) => (
              <tr key={p.id}>
                <td>
                  <Item p={p} />
                </td>
                <td>{p.category}</td>
                <td>{fmt(p.stock)}</td>
                <td>{fmt(p.safetyStock)}</td>
                <td>{p.forecast.historyDays ? fmt(p.forecast.demand) : "—"}</td>
                <td>
                  <span className={"badge " + p.forecast.status.split(" ")[0]}>
                    {p.forecast.status}
                  </span>
                </td>
                <td>
                  <div className="buttons">
                    {[
                      [Sparkles, "Order advice", "advice"],
                      [ArrowLeftRight, "Record movement", "move"],
                      [SquarePen, "Edit", "edit"],
                      [Archive, "Archive", "archive"],
                    ].map(([Icon, label, key]) => (
                      <button
                        key={key}
                        className="icon"
                        title={label}
                        aria-label={label + " " + p.name}
                        onClick={() => open(key, p)}
                      >
                        <Icon size={16} />
                      </button>
                    ))}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {!rows.length && (
        <p className="empty">
          {data.products.length
            ? "No matching products."
            : "Add a product to start tracking stock."}
        </p>
      )}
    </section>
  );
}
function Activity({ rows }) {
  return (
    <section className="panel list">
      <div className="sectionTitle">
        <h2>Latest 100 stock movements</h2>
      </div>
      <div className="scroll">
        <table>
          <thead>
            <tr>
              <th>Product</th>
              <th>Type</th>
              <th>Quantity</th>
              <th>Local time</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((m) => (
              <tr key={m.id}>
                <td>
                  <Item p={m} />
                </td>
                <td>
                  {m.kind === "SALE"
                    ? "Sale"
                    : m.kind === "OPENING"
                      ? "Opening stock"
                      : "Stock received"}
                </td>
                <td>
                  <b className={m.kind === "SALE" ? "minus" : "plus"}>
                    {m.kind === "SALE" ? (
                      <ArrowUpRight size={16} />
                    ) : (
                      <ArrowDownLeft size={16} />
                    )}
                    {fmt(m.quantity)}
                  </b>
                </td>
                <td>{new Date(m.occurredAt).toLocaleString()}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {!rows.length && <p className="empty">No movements yet.</p>}
    </section>
  );
}
function Dashboard() {
  const [page, setPage] = useState("Overview");
  const [data, setData] = useState(null);
  const [horizon, setHorizon] = useState(7);
  const [revision, refresh] = useState(0);
  const [filter, setFilter] = useState("All products");
  const [action, setAction] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  useEffect(() => {
    let alive = true;
    setError("");
    api("/dashboard?horizon=" + horizon)
      .then((d) => {
        if (alive) setData(d);
      })
      .catch((e) => {
        if (alive) setError(e.message);
      });
    return () => {
      alive = false;
    };
  }, [horizon, revision]);
  useEffect(() => {
    if (notice) {
      const tid = setTimeout(() => setNotice(""), 3200);
      return () => clearTimeout(tid);
    }
  }, [notice]);
  const open = (type, product) => setAction({ type, product });
  const go = (name, value = "All products") => {
    setFilter(value);
    setPage(name);
    window.scrollTo(0, 0);
  };
  const stats = summary(data?.products ?? []);
  return (
    <>
      <header>
        <div className="wrap bar">
          <Brand />
          <nav>
            {["Overview", "Inventory", "Activity"].map((n) => (
              <button
                key={n}
                aria-current={page === n ? "page" : undefined}
                onClick={() => go(n)}
              >
                {n}
              </button>
            ))}
          </nav>
          <div className="account">
            <i>A</i>Admin
            <button
              className="icon"
              title="Sign out"
              aria-label="Sign out"
              onClick={() => {
                sessionStorage.removeItem("token");
                location.reload();
              }}
            >
              <LogOut size={17} />
            </button>
          </div>
        </div>
      </header>
      <main className="wrap">
        <div className="head">
          <h1>{page === "Overview" ? "Inventory overview" : page}</h1>
          <div className="tools">
            <button
              className="icon"
              title="Refresh"
              aria-label="Refresh"
              onClick={() => refresh((x) => x + 1)}
            >
              <RefreshCw size={17} />
            </button>
            {page !== "Activity" && (
              <select
                aria-label="Forecast period"
                value={horizon}
                onChange={(e) => setHorizon(Number(e.target.value))}
              >
                <option value="7">Next 7 days</option>
                <option value="30">Next 30 days</option>
              </select>
            )}
            {data && (page === "Inventory" || !data?.products.length) && (
              <button
                className={data?.products.length ? "secondary" : "primary"}
                onClick={() => open("create")}
              >
                <Plus size={17} />
                Add product
              </button>
            )}
            {!!data?.products.length && (
              <button className="primary" onClick={() => open("move")}>
                <Plus size={17} />
                Record movement
              </button>
            )}
          </div>
        </div>
        {error && <p role="alert">{error} Use Refresh to retry.</p>}
        {!data && !error && <p>Loading inventory…</p>}
        {data && (
          <>
            {page === "Overview" && (
              <>
                <Stats
                  products={data.products}
                  stats={stats}
                  horizon={data.horizon}
                />
                <div className="split">
                  <React.Suspense
                    fallback={
                      <section className="panel">Loading chart…</section>
                    }
                  >
                    <Demand data={data} demand={stats.demand} />
                  </React.Suspense>
                  <Queue
                    orders={stats.orders}
                    open={open}
                    show={() => go("Inventory", "Needs reorder")}
                  />
                </div>
              </>
            )}
            {page === "Activity" ? (
              <Activity rows={data.movements} />
            ) : (
              <Catalog
                key={page}
                filter={filter}
                setFilter={setFilter}
                data={data}
                open={open}
              />
            )}
            {action && (
              <Actions
                action={action}
                data={data}
                close={() => setAction(null)}
                saved={() => {
                  setAction(null);
                  refresh((x) => x + 1);
                  setNotice("Inventory updated");
                }}
              />
            )}
          </>
        )}
        {notice && (
          <div className="toast" role="status">
            {notice}
          </div>
        )}
      </main>
    </>
  );
}
function App() {
  const [logged, setLogged] = useState(!!sessionStorage.getItem("token"));
  return logged ? <Dashboard /> : <Login enter={() => setLogged(true)} />;
}
createRoot(document.getElementById("root")).render(<App />);
