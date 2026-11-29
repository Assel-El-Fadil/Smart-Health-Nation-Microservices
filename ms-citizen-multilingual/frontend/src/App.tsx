import { FormEvent, useState } from "react";

type Language = "fr" | "ar" | "darija" | "zgh";

const labels: Record<Language, { title: string; subtitle: string; placeholder: string; send: string }> = {
  fr: { title: "Votre santé, simplement", subtitle: "Alertes publiques et orientation santé", placeholder: "Posez votre question...", send: "Envoyer" },
  ar: { title: "صحتك بسهولة", subtitle: "تنبيهات صحية وتوجيه", placeholder: "اكتب سؤالك...", send: "إرسال" },
  darija: { title: "صحّتك بسهولة", subtitle: "تنبيهات وتوجيه صحي", placeholder: "كتب سؤالك...", send: "صيفط" },
  zgh: { title: "ⵜⴰⵏⵎⵎⵉⵔⵜ ⵏ ⵜⵏⵎⵎⵉⵔⵜ", subtitle: "ⵉⵙⵍⴰⵏ ⴷ ⵓⵙⵏⴰⵡ", placeholder: "ⴰⵔ ⵙⵙⵏⵇ...", send: "ⴰⵣⵏ" }
};

export default function App() {
  const [language, setLanguage] = useState<Language>("fr");
  const [message, setMessage] = useState("");
  const [reply, setReply] = useState("");
  const [loading, setLoading] = useState(false);
  const copy = labels[language];

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!message.trim()) return;
    setLoading(true);
    try {
      const response = await fetch("/api/v1/citizen/assistant/chat", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ message, language })
      });
      const data = await response.json();
      setReply(data.message ?? "Une réponse n'est pas disponible pour le moment.");
    } catch {
      setReply("Le service est temporairement indisponible.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="shell" dir={language === "ar" || language === "zgh" ? "rtl" : "ltr"}>
      <header className="topbar">
        <span className="brand">MAROC SMART HEALTH NATION</span>
        <select value={language} onChange={(event) => setLanguage(event.target.value as Language)} aria-label="Langue">
          <option value="fr">Français</option>
          <option value="ar">العربية</option>
          <option value="darija">Darija</option>
          <option value="zgh">ⵜⴰⵎⴰⵣⵉⵖⵜ</option>
        </select>
      </header>
      <section className="hero">
        <p className="eyebrow">MULTILINGUAL CITIZEN LAYER</p>
        <h1>{copy.title}</h1>
        <p className="subtitle">{copy.subtitle}</p>
        <div className="card">
          <h2>Assistant citoyen</h2>
          <form onSubmit={submit}>
            <textarea value={message} onChange={(event) => setMessage(event.target.value)} placeholder={copy.placeholder} rows={4} />
            <button disabled={loading}>{loading ? "..." : copy.send}</button>
          </form>
          {reply && <p className="reply">{reply}</p>}
        </div>
      </section>
    </main>
  );
}

