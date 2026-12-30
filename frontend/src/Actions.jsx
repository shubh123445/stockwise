import React, { useEffect, useState, useRef } from "react";
import { X, Sparkles } from "lucide-react";
import { api } from "./api";

export default function Actions({ action, data, close, saved }) {
  const { type, product: p } = action;
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [answer, setAnswer] = useState(null);
  const [id, setId] = useState(p?.id ?? data.products[0]?.id);
  const [kind, setKind] = useState(action.kind ?? "SALE");
  const item = data.products.find((x) => x.id === Number(id));
  const dialog = useRef(null);
  useEffect(() => {
    dialog.current.showModal();
    if (type === "advice") {
      api("/products/" + id + "/advice?horizon=" + data.horizon, "POST")
        .then(setAnswer)
        .catch((e) => setError(e.message));
    }
  }, []);
  async function submit(e) {
    e.preventDefault();
    const fields = Object.fromEntries(new FormData(e.target));
    for (const key of ["quantity", "safetyStock", "openingStock"])
      if (key in fields) fields[key] = Number(fields[key]);
    setBusy(true);
    setError("");
    try {
      if (type === "create") await api("/products", "POST", fields);
      if (type === "edit") await api("/products/" + id, "PUT", fields);
      if (type === "archive") await api("/products/" + id, "DELETE");
      if (type === "move")
        await api("/products/" + id + "/movements", "POST", {
          kind,
          quantity: fields.quantity,
        });
      saved();
    } catch (e) {
      setError(e.message);
      setBusy(false);
    }
  }
  const title = {
    create: "Add product",
    edit: "Edit product",
    archive: "Archive product",
    move: "Record movement",
    advice: "Order recommendation",
  }[type];
  return (
    <dialog
      ref={dialog}
      onCancel={(e) => {
        e.preventDefault();
        if (!busy) close();
      }}
    >
      <div className="sectionTitle">
        <h2>{title}</h2>
        <button
          className="icon"
          onClick={close}
          aria-label="Close"
          disabled={busy}
        >
          <X />
        </button>
      </div>
      {type === "advice" ? (
        <>
          <h3>{p.name}</h3>
          <div className="formula">
            {p.forecast.demand} forecast + {p.safetyStock} safety − {p.stock} on
            hand
            <strong>Order {p.forecast.reorder} units</strong>
          </div>
          <p>
            Based on {p.forecast.sold} units sold in {p.forecast.historyDays}{" "}
            completed days. Forecast covers {data.horizon} days.
          </p>
          <section className="advice">
            <b>
              <Sparkles size={16} />{" "}
              {answer?.source ||
                (error ? "Explanation unavailable" : "Requesting explanation…")}
            </b>
            {answer && <p>{answer.text}</p>}
          </section>
        </>
      ) : (
        <form onSubmit={submit}>
          {type === "move" ? (
            <>
              <div className="toggle">
                {["SALE", "RECEIPT"].map((k) => (
                  <button
                    type="button"
                    key={k}
                    aria-pressed={kind === k}
                    onClick={() => setKind(k)}
                  >
                    {k === "SALE" ? "Sale" : "Stock received"}
                  </button>
                ))}
              </div>
              <label>
                Product
                <select value={id} onChange={(e) => setId(e.target.value)}>
                  {data.products.map((x) => (
                    <option value={x.id} key={x.id}>
                      {x.name} · {x.sku}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                Quantity · {item.stock} on hand
                <input
                  name="quantity"
                  type="number"
                  min="1"
                  max="1000000"
                  required
                  defaultValue="1"
                />
              </label>
            </>
          ) : type === "archive" ? (
            <p>
              Archive {p.name}? Its SKU stays reserved and its movement history
              is retained.
            </p>
          ) : (
            <>
              <label>
                Product name
                <input
                  name="name"
                  required
                  maxLength="90"
                  defaultValue={p?.name}
                />
              </label>
              {!p && (
                <label>
                  SKU
                  <input
                    name="sku"
                    pattern="[A-Za-z0-9_\-]+"
                    maxLength="32"
                    required
                    placeholder="e.g. AU-102"
                  />
                </label>
              )}
              <label>
                Category
                <input
                  name="category"
                  required
                  maxLength="45"
                  defaultValue={p?.category}
                />
              </label>
              {!p && (
                <label>
                  Opening stock
                  <input
                    name="openingStock"
                    type="number"
                    min="0"
                    max="1000000"
                    required
                    defaultValue="0"
                  />
                </label>
              )}
              <label>
                Safety stock
                <input
                  name="safetyStock"
                  type="number"
                  min="0"
                  max="1000000"
                  required
                  defaultValue={p?.safetyStock ?? 5}
                />
              </label>
            </>
          )}
          <button className="primary" disabled={busy}>
            {busy ? "Saving…" : type === "edit" ? "Save changes" : title}
          </button>
        </form>
      )}
      {error && <p role="alert">{error}</p>}
    </dialog>
  );
}
