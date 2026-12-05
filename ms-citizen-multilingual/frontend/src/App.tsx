import { Fragment, type ReactNode, FormEvent, useEffect, useRef, useState } from "react";
import PharmacyMap, { type PharmacyMapItem } from "./components/PharmacyMap";

type Language = "fr" | "ar" | "darija" | "zgh";
type View = "home" | "alerts" | "pharmacies";

type AssistantSource = { document_id: string; title: string; chunk_index: number };
type ChatMessage = { id: number; role: "user" | "assistant"; text: string; sources: AssistantSource[]; pending?: string | null; action?: string | null; suggestions?: string[]; question?: string; language?: string | null };
type TranslateTarget = "fr" | "ar" | "darija" | "zgh";
type AlertItem = { alert_id: string; title: string; message: string; language: string; province_code: string; severity: string; published_at: string };
type Zone = { code: string; names: Record<string, string> };
type Channel = "web" | "sms" | "email" | "push";
type SubscriptionDetail = { subscription_id: string; language: Language; province_code: string; channel: string; destination: string; status: string; consent_recorded_at: string; created_at: string };
type NotificationItem = { event_id: string; subscription_id: string | null; alert_id: string | null; channel: string; status: string; message: string; created_at: string };

const MAX_MESSAGE_LENGTH = 2000;
const REQUEST_TIMEOUT_MS = 30000;
const SESSION_TIMEOUT_MS = 15 * 60 * 1000;
const TOKEN_KEY = "citizen-token";

// The portal has no account yet, so each browser keeps one opaque token that
// scopes its own subscriptions and notifications. It never leaves the backend
// except through the X-Citizen-Token header.
function getCitizenToken(): string {
  try {
    const existing = window.localStorage.getItem(TOKEN_KEY);
    if (existing) return existing;
    const fresh = crypto.randomUUID?.() ?? `citizen-${Date.now()}-${Math.random().toString(16).slice(2)}`;
    window.localStorage.setItem(TOKEN_KEY, fresh);
    return fresh;
  } catch {
    return `citizen-${Date.now()}-${Math.random().toString(16).slice(2)}`;
  }
}

function zoneName(zones: Zone[], code: string, language: Language): string {
  const zone = zones.find((item) => item.code === code);
  return zone?.names[language] ?? zone?.names.fr ?? code;
}

function channelLabel(channel: string, extras: ExtraCopy): string {
  switch (channel) {
    case "web": return extras.channelWeb;
    case "sms": return extras.channelSms;
    case "email": return extras.channelEmail;
    case "push": return extras.channelPush;
    default: return channel;
  }
}

const languageNames: Record<Language, string> = { fr: "Français", ar: "العربية", darija: "Darija", zgh: "ⵜⴰⵎⴰⵣⵉⵖⵜ" };

// Additional UI strings for the subscription/notification flow. Kept apart from
// the historical Copy map so the existing translations stay untouched. The
// Amazigh (zgh) entries are AI drafts and must be reviewed by a native speaker.
type ExtraCopy = {
  subscribeCta: string; subscriptionTitle: string; subscriptionLead: string;
  zone: string; zonePlaceholder: string; languageField: string; channel: string;
  channelWeb: string; channelSms: string; channelEmail: string; channelPush: string;
  destination: string; destinationPlaceholder: string; destinationHint: string;
  confirmSubscription: string; submitting: string; subscriptionCreated: string;
  subscriptionPending: string; subscriptionActive: string; subscriptionError: string; zoneRequired: string;
  emailInvalid: string; coordinatesInvalid: string; mySubscriptions: string;
  noSubscription: string; status: string; unsubscribe: string; unsubscribeConfirm: string;
  myNotifications: string; noNotifications: string; simulated: string; openAlert: string;
  demoTitle: string; demoText: string; demoButton: string; demoDone: string; demoEmpty: string;
  demoAlertTitle: string; demoAlertMessage: string; assistantThinking: string;
  retry: string; openSubscriptions: string; openAlerts: string; openPharmacies: string;
  zoneDemoNote: string; choiceConsult: string; choiceSubscribe: string; choiceBoth: string;
  expandAssistant: string; restoreAssistant: string; closeAssistant: string;
  translateLabel: string; translating: string;
  listen: string; stopListening: string; voiceUnavailable: string;
};

const extraCopy: Record<Language, ExtraCopy> = {
  fr: {
    subscribeCta: "M'abonner aux alertes", subscriptionTitle: "S'abonner aux alertes",
    subscriptionLead: "Choisissez votre zone, la langue et le canal. Le canal web est actif immédiatement ; les autres canaux restent en attente de vérification.",
    zone: "Zone", zonePlaceholder: "Choisir une zone", languageField: "Langue de réception", channel: "Canal",
    channelWeb: "Web (dans le portail)", channelSms: "SMS", channelEmail: "E-mail", channelPush: "Notification push",
    destination: "Coordonnées", destinationPlaceholder: "Téléphone, e-mail ou identifiant",
    destinationHint: "Le canal web ne demande aucune coordonnée : tout se passe dans le portail.",
    confirmSubscription: "Confirmer l'abonnement", submitting: "Envoi en cours…",
    subscriptionCreated: "Abonnement enregistré.", subscriptionPending: "Abonnement en attente de vérification.",
    subscriptionActive: "Abonnement actif.",
    subscriptionError: "L'abonnement n'a pas pu être enregistré. Vos choix sont conservés ; réessayez.",
    zoneRequired: "Choisissez une zone.", emailInvalid: "Saisissez une adresse e-mail valide.",
    coordinatesInvalid: "Saisissez des coordonnées valides (au moins 6 chiffres pour SMS / push).",
    mySubscriptions: "Mon abonnement", noSubscription: "Aucun abonnement enregistré pour ce navigateur.",
    status: "Statut", unsubscribe: "Se désabonner", unsubscribeConfirm: "Confirmer le désabonnement de cet abonnement ?",
    myNotifications: "Mes notifications", noNotifications: "Aucune notification pour le moment.",
    simulated: "Simulé", openAlert: "Voir l'alerte",
    demoTitle: "Démo — alerte simulée", demoText: "Génère une alerte test pour votre zone. Aucun envoi réel : les événements sont marqués simulés.",
    demoButton: "Générer une alerte test", demoDone: "Alerte test envoyée. Rejouer ne crée pas de doublon.",
    demoEmpty: "Aucun abonnement actif pour cette zone : aucune notification n'a été créée. Abonnez-vous d'abord.",
    demoAlertTitle: "Alerte test (démo)", demoAlertMessage: "Ceci est une alerte synthétique de démonstration. Rejouer ne crée pas de doublon.",
    assistantThinking: "L'assistant prépare sa réponse…", retry: "Réessayer", openSubscriptions: "Ouvrir les abonnements",
    openAlerts: "Ouvrir les alertes", openPharmacies: "Ouvrir les pharmacies",
    zoneDemoNote: "Liste de démonstration : six provinces seulement, sans lien avec la liste officielle de Pharmacy Sentinel.",
    choiceConsult: "Consulter les alertes", choiceSubscribe: "M'abonner aux alertes", choiceBoth: "Les deux",
    expandAssistant: "Agrandir la fenêtre", restoreAssistant: "Réduire la fenêtre", closeAssistant: "Fermer l'assistant",
    translateLabel: "Traduire cette réponse", translating: "Traduction…",
    listen: "Écouter la réponse", stopListening: "Arrêter la lecture",
    voiceUnavailable: "Aucune voix n'est installée pour cette langue sur cet appareil."
  },
  ar: {
    subscribeCta: "الاشتراك في التنبيهات", subscriptionTitle: "الاشتراك في التنبيهات",
    subscriptionLead: "اختر الإقليم واللغة والقناة. قناة الويب تصبح نشطة فوراً، أما القنوات الأخرى فتبقى في انتظار التحقق.",
    zone: "الإقليم", zonePlaceholder: "اختر إقليماً", languageField: "لغة الاستلام", channel: "القناة",
    channelWeb: "الويب (داخل البوابة)", channelSms: "رسالة قصيرة", channelEmail: "البريد الإلكتروني", channelPush: "إشعار فوري",
    destination: "بيانات الاتصال", destinationPlaceholder: "هاتف أو بريد إلكتروني",
    destinationHint: "قناة الويب لا تتطلب بيانات اتصال: كل شيء يتم داخل البوابة.",
    confirmSubscription: "تأكيد الاشتراك", submitting: "جارٍ الإرسال…",
    subscriptionCreated: "تم تسجيل الاشتراك.", subscriptionPending: "الاشتراك في انتظار التحقق.",
    subscriptionActive: "الاشتراك نشط.",
    subscriptionError: "تعذر تسجيل الاشتراك. اختياراتك محفوظة، حاول مرة أخرى.",
    zoneRequired: "اختر إقليماً.", emailInvalid: "أدخل بريداً إلكترونياً صالحاً.",
    coordinatesInvalid: "أدخل بيانات اتصال صالحة (6 أرقام على الأقل للرسائل القصيرة أو الإشعارات الفورية).",
    mySubscriptions: "اشتراكي", noSubscription: "لا يوجد اشتراك مسجل على هذا المتصفح.",
    status: "الحالة", unsubscribe: "إلغاء الاشتراك", unsubscribeConfirm: "تأكيد إلغاء هذا الاشتراك؟",
    myNotifications: "إشعاراتي", noNotifications: "لا توجد إشعارات حالياً.",
    simulated: "محاكاة", openAlert: "عرض التنبيه",
    demoTitle: "عرض توضيحي — تنبيه محاكى", demoText: "يُنشئ تنبيهاً تجريبياً لإقليمك. لا يوجد إرسال حقيقي: الأحداث موسومة بالمحاكاة.",
    demoButton: "إنشاء تنبيه تجريبي", demoDone: "تم إرسال التنبيه التجريبي. إعادة التشغيل لا تُنشئ تكراراً.",
    demoEmpty: "لا يوجد اشتراك نشط لهذا الإقليم: لم يُنشأ أي إشعار. اشترك أولاً.",
    demoAlertTitle: "تنبيه تجريبي (عرض)", demoAlertMessage: "هذا تنبيه اصطناعي للعرض. إعادة التشغيل لا تُنشئ تكراراً.",
    assistantThinking: "المساعد يحضّر إجابته…", retry: "إعادة المحاولة", openSubscriptions: "فتح الاشتراكات",
    openAlerts: "فتح التنبيهات", openPharmacies: "فتح الصيدليات",
    zoneDemoNote: "قائمة تجريبية: ست مقاطعات فقط، وليست القائمة الرسمية لـ Pharmacy Sentinel.",
    choiceConsult: "الاطلاع على التنبيهات", choiceSubscribe: "الاشتراك في التنبيهات", choiceBoth: "الاثنين",
    expandAssistant: "تكبير النافذة", restoreAssistant: "تصغير النافذة", closeAssistant: "إغلاق المساعد",
    translateLabel: "ترجمة هذا الرد", translating: "جار الترجمة…",
    listen: "استمع إلى الرد", stopListening: "إيقاف القراءة",
    voiceUnavailable: "لا يوجد صوت مثبت لهذه اللغة على هذا الجهاز."
  },
  darija: {
    subscribeCta: "اشترك فالتنبيهات", subscriptionTitle: "الاشتراك فالتنبيهات",
    subscriptionLead: "ختار الإقليم واللغة والقناة. قناة الويب كتولي نشيطة دغيا، والقنوات لخرين كيبقاو فانتظار التحقق.",
    zone: "الإقليم", zonePlaceholder: "ختار إقليم", languageField: "لغة الاستقبال", channel: "القناة",
    channelWeb: "الويب (فالبوابة)", channelSms: "رسالة قصيرة", channelEmail: "إيميل", channelPush: "إشعار فوري",
    destination: "بيانات الاتصال", destinationPlaceholder: "تيليفون ولا إيميل",
    destinationHint: "قناة الويب ما كتطلبش بيانات: كلشي كيتم فالبوابة.",
    confirmSubscription: "أكد الاشتراك", submitting: "جاري الإرسال…",
    subscriptionCreated: "تسجل الاشتراك.", subscriptionPending: "الاشتراك فانتظار التحقق.",
    subscriptionActive: "الاشتراك نشيط.",
    subscriptionError: "ما قدرناش نسجلو الاشتراك. الاختيارات ديالك محفوظة، عاود جرب.",
    zoneRequired: "ختار إقليم.", emailInvalid: "دخل إيميل صحيح.",
    coordinatesInvalid: "دخل بيانات صحيحة (6 أرقام على الأقل للرسائل ولا الإشعارات).",
    mySubscriptions: "الاشتراك ديالي", noSubscription: "ما كاين حتى اشتراك مسجل فهاد المتصفح.",
    status: "الحالة", unsubscribe: "ألغي الاشتراك", unsubscribeConfirm: "تأكيد إلغاء هاد الاشتراك؟",
    myNotifications: "الإشعارات ديالي", noNotifications: "ما كاين حتى إشعار دابا.",
    simulated: "محاكاة", openAlert: "شوف التنبيه",
    demoTitle: "عرض — تنبيه محاكى", demoText: "كيصنع تنبيه تجريبي للإقليم ديالك. ما كاين حتى إرسال حقيقي: الأحداث موسومة بالمحاكاة.",
    demoButton: "صنع تنبيه تجريبي", demoDone: "تصيفط التنبيه التجريبي. عاود ما كيديرش تكرار.",
    demoEmpty: "ما كاين حتى اشتراك نشط فهاد الإقليم: ما تصاوب حتى إشعار. اشترك أولاً.",
    demoAlertTitle: "تنبيه تجريبي (عرض)", demoAlertMessage: "هاد تنبيه اصطناعي للعرض. عاود ما كيديرش تكرار.",
    assistantThinking: "المساعد كيحضر الجواب…", retry: "عاود المحاولة", openSubscriptions: "حل الاشتراكات",
    openAlerts: "حل التنبيهات", openPharmacies: "حل الصيدليات",
    zoneDemoNote: "لائحة تجريبية: ستة أقاليم فقط، ماشي اللائحة الرسمية ديال Pharmacy Sentinel.",
    choiceConsult: "نشوف التنبيهات", choiceSubscribe: "نشترك فالتنبيهات", choiceBoth: "بجوج",
    expandAssistant: "كبر النافذة", restoreAssistant: "صغر النافذة", closeAssistant: "سد المساعد",
    translateLabel: "ترجم هاد الجواب", translating: "كترجم…",
    listen: "سمع الجواب", stopListening: "وقف القراية",
    voiceUnavailable: "ما كاين حتى صوت مثبت لهاد اللغة فهاد الجهاز."
  },
  zgh: {
    subscribeCta: "ⵙⵙⵓⵜⵜⴳ ⵉⵙⵍⴰⵏ", subscriptionTitle: "ⴰⵙⵙⵓⵜⵜⴳ ⵏ ⵉⵙⵍⴰⵏ",
    subscriptionLead: "ⴼⵔⵏ ⵉⵎⵏⵣⵡⵉ، ⵜⵓⵜⵍⴰⵢⵜ ⴷ ⵓⴳⴰⵍⵉ. ⴰⴳⴰⵍⵉ ⵏ ⵡⵉⴱ ⵉⵎⵙⵙⵉⵏ ⴷⵉⵖⵢⴰ؛ ⵉⴳⴰⵍⵉⵏ ⵢⴰⴹⵏⵉⵏ ⴳ ⵓⵙⵙⵓⵍⴼ ⵏ ⵓⵙⵙⵏⵜⵎ.",
    zone: "ⴰⵎⵏⵣⵡⵉ", zonePlaceholder: "ⴼⵔⵏ ⴰⵎⵏⵣⵡⵉ", languageField: "ⵜⵓⵜⵍⴰⵢⵜ ⵏ ⵓⵎⵙⴰⵡⴰⵍ", channel: "ⴰⴳⴰⵍⵉ",
    channelWeb: "ⵡⵉⴱ (ⴳ ⵓⵙⵏⵓⴱⴳ)", channelSms: "SMS", channelEmail: "ⵉⵎⴰⵢⵍ", channelPush: "ⵉⵙⵙⵓⵜⵜⴳ",
    destination: "ⵜⵉⵏⵏⵉ ⵏ ⵓⵎⵙⴰⵡⴰⵍ", destinationPlaceholder: "ⵜⵉⵍⵉⴼⵓⵏ ⵏⵉⵖ ⵉⵎⴰⵢⵍ",
    destinationHint: "ⴰⴳⴰⵍⵉ ⵏ ⵡⵉⴱ ⵓⵔ ⵉⵜⵜⴰⵍⴰⴱ ⵜⵉⵏⵏⵉ.",
    confirmSubscription: "ⵙⵙⵏⵜⵎ ⴰⵙⵙⵓⵜⵜⴳ", submitting: "ⴰⵣⵏ…",
    subscriptionCreated: "ⵉⵜⵜⵡⴰⵙⵙⵓⵜⵜⴳ.", subscriptionPending: "ⴰⵙⵙⵓⵜⵜⴳ ⴳ ⵓⵙⵙⵓⵍⴼ.",
    subscriptionActive: "ⴰⵙⵙⵓⵜⵜⴳ ⵉⵎⵙⵙⵉⵏ.",
    subscriptionError: "ⵓⵔ ⵉⵣⵎⵉⵔ ⴰⴷ ⵉⵜⵜⵡⴰⵙⵙⵓⵜⵜⴳ. ⴰⵍⵙ.",
    zoneRequired: "ⴼⵔⵏ ⴰⵎⵏⵣⵡⵉ.", emailInvalid: "ⵙⵙⴽⵜⵉ ⵉⵎⴰⵢⵍ ⵉⵎⵙⵙⵉ.",
    coordinatesInvalid: "ⵙⵙⴽⵜⵉ ⵜⵉⵏⵏⵉ ⵉⵎⵙⵙⵉⵏ.",
    mySubscriptions: "ⴰⵙⵙⵓⵜⵜⴳ ⵉⵏⵓ", noSubscription: "ⵓⵔ ⵉⵍⵍⴰ ⵓⵙⵙⵓⵜⵜⴳ.",
    status: "ⴰⴷⴷⴰⴷ", unsubscribe: "ⵙⵔ ⴰⵙⵙⵓⵜⵜⴳ", unsubscribeConfirm: "ⵜⵙⵙⵏⵜⵎⴷ ⴰⴷ ⵜⵙⵔⴷ ⴰⵙⵙⵓⵜⵜⴳ ⴰ?",
    myNotifications: "ⵉⵙⵙⵓⵜⵜⴳⵏ ⵉⵏⵓ", noNotifications: "ⵓⵔ ⵉⵍⵍⴰ ⵓⵙⵙⵓⵜⵜⴳ.",
    simulated: "ⴰⵎⵓⴷⵓ", openAlert: "ⵙⵙⵏ ⴰⵙⵍⴰⵏ",
    demoTitle: "ⴰⵎⵓⴷⵓ — ⴰⵙⵍⴰⵏ ⴰⵎⵓⴷⵓ", demoText: "ⵉⵙⴽⵔ ⴰⵙⵍⴰⵏ ⵏ ⵓⵔⵎ ⵉ ⵓⵎⵏⵣⵡⵉ ⵏⵏⴽ.",
    demoButton: "ⵙⴽⵔ ⴰⵙⵍⴰⵏ ⵏ ⵓⵔⵎ", demoDone: "ⵉⵜⵜⵡⴰⵣⵏ.",
    demoEmpty: "ⵓⵔ ⵉⵍⵍⴰ ⵓⵙⵙⵓⵜⵜⴳ ⵉⵎⵙⵙⵉⵏ: ⵓⵔ ⵉⵜⵜⵡⴰⵙⴽⵔ ⵓⵙⵙⵓⵜⵜⴳ.",
    demoAlertTitle: "ⴰⵙⵍⴰⵏ ⵏ ⵓⵔⵎ", demoAlertMessage: "ⴰⵙⵍⴰⵏ ⴰⵎⵓⴷⵓ ⵏ ⵓⵙⵙⵏ.",
    assistantThinking: "ⴰⵎⵙⵙⵏ ⴰⵔ ⵉⵙⵙⵓⵍⴼ ⵜⴰⵡⴰⵔⵉⵜ…", retry: "ⴰⵍⵙ ⵜⵉⴼⵉⵏ", openSubscriptions: "ⵔⵎⵓ ⵉⵙⵙⵓⵜⵜⴳⵏ",
    openAlerts: "ⵔⵎⵓ ⵉⵙⵍⴰⵏ", openPharmacies: "ⵔⵎⵓ ⵜⵉⵎⵙⵙⵉⵔⵉⵏ",
    zoneDemoNote: "ⵜⴰⵍⴳⴰⵎⵜ ⵏ ⵓⵙⵏⵉⵎⵍ: 6 ⵜⵎⵏⵣⵡⵉⵏ ⵖⴰⵙ، ⵎⴰⵛⵉ ⵜⴰⵍⴳⴰⵎⵜ ⵜⵓⵏⵚⵉⴱⵜ ⵏ Pharmacy Sentinel.",
    choiceConsult: "ⵙⵙⵏⵖ ⵉⵙⵍⴰⵏ", choiceSubscribe: "ⵙⵙⵓⵜⵜⴳ ⵉⵙⵍⴰⵏ", choiceBoth: "ⵙⵏⴰⵜ",
    expandAssistant: "ⵙⵎⵖⵓⵔ ⵜⴰⵙⵎⵉⵍⵜ", restoreAssistant: "ⵙⵎⵥⵥⵉ ⵜⴰⵙⵎⵉⵍⵜ", closeAssistant: "ⵔⴳⵍ ⴰⵎⵙⵙⵏ",
    translateLabel: "ⵙⵙⵓⵏⴼⵓ ⵜⵓⵔⴰ ⴰⴷ", translating: "ⵜⴰⵙⵙⵓⵏⴼⴰ…",
    listen: "ⵙⴼⵍⴷ ⵜⵓⵔⴰ", stopListening: "ⵙⴱⴷ ⵜⵉⵖⵔⵉ",
    voiceUnavailable: "ⵓⵔ ⵉⵍⵍⴰ ⵓⵎⵙⵍⵉ ⵉ ⵜⵓⵜⵍⴰⵢⵜ ⴰⴷ."
  }
};

type Copy = {
  home: string; alerts: string; pharmacies: string; heroEyebrow: string; heroTitle: string; heroSubtitle: string;
  viewAlerts: string; talkAssistant: string; featuredEyebrow: string; featuredTitle: string; allAlerts: string;
  featureNearTitle: string; featureNearText: string; featureLanguageTitle: string; featureLanguageText: string;
  featureAssistantTitle: string; featureAssistantText: string; publicInfo: string; alertsTitle: string; alertsLead: string;
  orientation: string; pharmaciesTitle: string;
  pharmaciesLead: string; demoData: string; searchPlaceholder: string; allCities: string; allMedicines: string;
  openNow: string; results: string; sortDistance: string; open: string; closed: string; noResultsTitle: string;
  noResultsText: string; assistantOnline: string; assistantTitle: string; assistantGreeting: string;
  assistantHelp: string; assistantPlaceholder: string; assistantDisclaimer: string; send: string; help: string;
  sourcesLabel: string; sourcesHint: string; stepQuestion: string; stepSearch: string; stepAnswer: string;
  editLabel: string; copyMessage: string; cancelEdit: string; resendEdit: string;
  errorEmpty: string; errorTooLong: string; errorUnavailable: string; errorTimeout: string;
  clearConversation: string; sessionExpired: string; alertsEmpty: string; alertsEmptyText: string;
  suggestions: string[];
  footerSources: string;
};

const translations: Record<Language, Copy> = {
  fr: {
    home: "Accueil", alerts: "Alertes", pharmacies: "Pharmacies", heroEyebrow: "MULTILINGUAL CITIZEN LAYER",
    heroTitle: "Votre santé, simplement.", heroSubtitle: "Les informations de santé publique utiles, dans votre langue.",
    viewAlerts: "Voir les alertes", talkAssistant: "Parler à l'assistant", featuredEyebrow: "À LA UNE",
    featuredTitle: "Ce qui se passe près de vous", allAlerts: "Toutes les alertes", featureNearTitle: "Une information proche",
    featureNearText: "Choisissez une province pour voir les informations qui vous concernent.", featureLanguageTitle: "Dans votre langue",
    featureLanguageText: "Français, arabe, Darija et Amazigh. Le choix reste toujours réversible.",
    featureAssistantTitle: "Un assistant prudent", featureAssistantText: "Une orientation claire, sans diagnostic ni prescription.",
    publicInfo: "INFORMATIONS PUBLIQUES", alertsTitle: "Alertes par province",
    alertsLead: "Les alertes publiées et validées par les autorités compétentes.",
    orientation: "ORIENTATION SANTÉ",
    pharmaciesTitle: "Trouver une pharmacie", pharmaciesLead: "Recherchez une pharmacie, un médicament ou une ville près de vous.",
    demoData: "Données de démonstration", searchPlaceholder: "Ville, quartier ou pharmacie", allCities: "Toutes les villes",
    allMedicines: "Tous les médicaments", openNow: "Ouvert maintenant", results: "pharmacies", sortDistance: "Tri : distance",
    open: "Ouvert maintenant", closed: "Fermé", noResultsTitle: "Aucun résultat à afficher",
    noResultsText: "Cette page est une démonstration : elle ne contient aucune pharmacie réelle. Une liste vide ne prouve pas qu'aucune pharmacie n'est ouverte, et le portail ne peut pas vérifier la disponibilité d'un médicament.",
    assistantOnline: "En ligne", assistantTitle: "Assistant citoyen", assistantGreeting: "Bonjour 👋",
    assistantHelp: "Je peux vous aider avec les alertes, les pharmacies et l'orientation générale.",
    assistantPlaceholder: "Posez votre question", assistantDisclaimer: "L'assistant informe, il ne diagnostique pas et ne prescrit pas. Pour un problème de santé, consultez un professionnel.",
    send: "Envoyer →", help: "Besoin d'aide ?", sourcesLabel: "D'après ces documents",
    sourcesHint: "Documents officiels sur lesquels s'appuie cette réponse",
    editLabel: "Modifier le message", copyMessage: "Copier le message", cancelEdit: "Annuler", resendEdit: "Renvoyer",
    stepQuestion: "Question", stepSearch: "Recherche", stepAnswer: "Réponse",
    errorEmpty: "Écrivez une question avant de l'envoyer.",
    errorTooLong: "Votre message est trop long. 2000 caractères maximum.",
    errorUnavailable: "Le service est momentanément indisponible. Réessayez dans un instant.",
    errorTimeout: "La réponse prend trop de temps. Réessayez dans un instant.",
    clearConversation: "Effacer la conversation", sessionExpired: "Conversation effacée après 15 minutes d'inactivité.",
    alertsEmpty: "Aucune alerte à afficher", alertsEmptyText: "Le portail n'affiche que les alertes validées qu'il a réellement reçues. Il ne reçoit pas encore de flux direct de Pharmacy Sentinel : une page vide ne permet donc pas de conclure qu'il n'y a aucune alerte.",
    suggestions: ["Comment fonctionnent les alertes ?", "Comment m'abonner aux alertes ?", "À quoi sert la page Pharmacies ?"],
    footerSources: "Information publique · Sources validées"
  },
  ar: {
    home: "الرئيسية", alerts: "التنبيهات", pharmacies: "الصيدليات", heroEyebrow: "بوابة المواطن متعددة اللغات",
    heroTitle: "صحتك بسهولة.", heroSubtitle: "معلومات صحية عمومية مفيدة بلغتك.",
    viewAlerts: "عرض التنبيهات", talkAssistant: "تحدث مع المساعد", featuredEyebrow: "أهم المعلومات",
    featuredTitle: "ما يحدث بالقرب منك", allAlerts: "جميع التنبيهات", featureNearTitle: "معلومة قريبة منك",
    featureNearText: "اختر إقليماً للاطلاع على المعلومات التي تهمك.", featureLanguageTitle: "بلغتك",
    featureLanguageText: "الفرنسية والعربية والدارجة والأمازيغية. يمكنك تغيير اللغة في أي وقت.",
    featureAssistantTitle: "مساعد مسؤول", featureAssistantText: "توجيه واضح، بدون تشخيص أو وصف علاج.",
    publicInfo: "معلومات عمومية", alertsTitle: "التنبيهات حسب الإقليم",
    alertsLead: "تنبيهات منشورة ومصادق عليها من طرف الجهات المختصة.",
    orientation: "التوجيه الصحي",
    pharmaciesTitle: "البحث عن صيدلية", pharmaciesLead: "ابحث عن صيدلية أو دواء أو مدينة بالقرب منك.",
    demoData: "بيانات تجريبية", searchPlaceholder: "مدينة أو حي أو اسم الصيدلية", allCities: "جميع المدن",
    allMedicines: "جميع الأدوية", openNow: "مفتوح الآن", results: "صيدليات", sortDistance: "الترتيب: المسافة",
    open: "مفتوح الآن", closed: "مغلق", noResultsTitle: "لا نتائج للعرض",
    noResultsText: "هذه الصفحة عرض توضيحي ولا تحتوي على أي صيدلية حقيقية. القائمة الفارغة لا تثبت عدم وجود صيدلية مفتوحة، ولا يمكن للبوابة التحقق من توفر دواء.",
    assistantOnline: "متصل", assistantTitle: "المساعد المواطن", assistantGreeting: "مرحباً 👋",
    assistantHelp: "يمكنني مساعدتك في التنبيهات والصيدليات والتوجيه العام.",
    assistantPlaceholder: "اكتب سؤالك", assistantDisclaimer: "المساعد يقدّم معلومات فقط، ولا يشخّص ولا يصف علاجًا. لأي مشكلة صحية، استشر مختصًا.",
    send: "إرسال ←", help: "هل تحتاج إلى مساعدة؟", sourcesLabel: "بناءً على هذه الوثائق",
    sourcesHint: "وثائق رسمية تعتمد عليها هذه الإجابة",
    editLabel: "تعديل الرسالة", copyMessage: "نسخ الرسالة", cancelEdit: "إلغاء", resendEdit: "إعادة الإرسال",
    stepQuestion: "السؤال", stepSearch: "البحث", stepAnswer: "الإجابة",
    errorEmpty: "اكتب سؤالك قبل الإرسال.",
    errorTooLong: "رسالتك طويلة جدا. 2000 حرف كحد أقصى.",
    errorUnavailable: "الخدمة غير متاحة مؤقتا. حاول مرة أخرى بعد قليل.",
    errorTimeout: "الجواب يستغرق وقتا طويلا. حاول مرة أخرى بعد قليل.",
    clearConversation: "مسح المحادثة", sessionExpired: "تم مسح المحادثة بعد 15 دقيقة من عدم النشاط.",
    alertsEmpty: "لا توجد تنبيهات للعرض", alertsEmptyText: "لا تعرض البوابة إلا التنبيهات المصادق عليها والتي وصلتها فعلا. لا تتلقى البوابة بعد تدفقا مباشرا من Pharmacy Sentinel: الصفحة الفارغة لا تثبت عدم وجود أي تنبيه.",
    suggestions: ["كيف تعمل التنبيهات؟", "كيف أشترك في التنبيهات؟", "ما فائدة صفحة الصيدليات؟"],
    footerSources: "معلومات عمومية · مصادر موثوقة"
  },
  darija: {
    home: "الرئيسية", alerts: "التنبيهات", pharmacies: "الصيدليات", heroEyebrow: "بوابة المواطن بلغات مختلفة",
    heroTitle: "صحّتك بسهولة.", heroSubtitle: "معلومات صحية عمومية مفيدة وباللغة اللي كتفهم.",
    viewAlerts: "شوف التنبيهات", talkAssistant: "هضر مع المساعد", featuredEyebrow: "المهم دابا",
    featuredTitle: "شنو كاين قريب ليك", allAlerts: "شوف التنبيهات كاملين", featureNearTitle: "معلومة قريبة ليك",
    featureNearText: "ختار الإقليم باش تشوف المعلومات اللي كتهمك.", featureLanguageTitle: "باللغة اللي كتفضل",
    featureLanguageText: "الفرنسية والعربية والدارجة والأمازيغية. تقدر تبدل اللغة ف أي وقت.",
    featureAssistantTitle: "مساعد مسؤول", featureAssistantText: "توجيه واضح، بلا تشخيص وبلا وصف الدوا.",
    publicInfo: "معلومات عمومية", alertsTitle: "التنبيهات حسب الإقليم",
    alertsLead: "تنبيهات منشورة ومصادق عليها من الجهات المختصة.",
    orientation: "التوجيه الصحي",
    pharmaciesTitle: "قلب على صيدلية", pharmaciesLead: "قلب على صيدلية ولا دوا ولا مدينة قريبة ليك.",
    demoData: "بيانات تجريبية", searchPlaceholder: "المدينة ولا الحومة ولا اسم الصيدلية", allCities: "المدن كاملين",
    allMedicines: "الأدوية كاملين", openNow: "محلولة دابا", results: "صيدليات", sortDistance: "الترتيب: القرب",
    open: "محلولة دابا", closed: "مسدودة", noResultsTitle: "ما كاين حتى نتيجة",
    noResultsText: "هاد الصفحة عرض توضيحي وما فيهاش حتى صيدلية حقيقية. اللائحة الخاوية ما كتثبتش بلي ما كايناش صيدلية محلولة، والبوابة ما كتقدرش تتحقق من توفر الدواء.",
    assistantOnline: "خدام", assistantTitle: "المساعد المواطن", assistantGreeting: "سلام 👋",
    assistantHelp: "نقدر نعاونك فالتنبيهات والصيدليات والتوجيه العام.",
    assistantPlaceholder: "كتب سؤالك", assistantDisclaimer: "المساعد كيعطي غير معلومات، ما كيشخّصش وما كيكتبش الدوا. إلا عندك مشكل صحي، سير عند الطبيب.",
    send: "صيفط ←", help: "محتاج المساعدة؟", sourcesLabel: "حسب هاد الوثائق",
    sourcesHint: "وثائق رسمية هاد الجواب مبني عليها",
    editLabel: "بدّل الرسالة", copyMessage: "نسخ الرسالة", cancelEdit: "إلغاء", resendEdit: "عاود صيفط",
    stepQuestion: "السؤال", stepSearch: "البحث", stepAnswer: "الجواب",
    errorEmpty: "كتب سؤالك قبل ما تصيفطو.",
    errorTooLong: "الرسالة طويلة بزاف. 2000 حرف كحد أقصى.",
    errorUnavailable: "الخدمة ما خداماش دابا. عاود المحاولة من بعد شوية.",
    errorTimeout: "الجواب كياخد وقت طويل. عاود المحاولة من بعد شوية.",
    clearConversation: "مسح المحادثة", sessionExpired: "تمسحات المحادثة من بعد 15 دقيقة بلا نشاط.",
    alertsEmpty: "ما كايناش تنبيهات للعرض", alertsEmptyText: "البوابة كتعرض غير التنبيهات المصادق عليها واللي توصلتها بصح. مازال ما كتوصلها حتى تدفق مباشر من Pharmacy Sentinel: الصفحة الخاوية ما كتثبتش بلي ما كاين حتى تنبيه.",
    suggestions: ["كيفاش خدامين التنبيهات؟", "كيفاش نشترك فالتنبيهات؟", "شنو فايدة صفحة الصيدليات؟"],
    footerSources: "معلومات عمومية · مصادر موثوقة"
  },
  zgh: {
    home: "ⴰⵙⵏⵓⴱⴳ", alerts: "ⵉⵙⵍⴰⵏ", pharmacies: "ⵜⵉⵎⵙⵙⵉⵔⵉⵏ", heroEyebrow: "ⴰⵙⵏⵓⴱⴳ ⵏ ⵓⵎⵙⵙⵏ ⵙ ⵜⵏⵉⵍⴰ",
    heroTitle: "ⵜⴰⵏⵎⵎⵉⵔⵜ ⵏ ⵜⵏⵎⵎⵉⵔⵜ.", heroSubtitle: "ⵉⵙⵍⴰⵏ ⵏ ⵜⵏⵎⵎⵉⵔⵜ ⵙ ⵜⵙⵏⵉⵔⵜ ⵏⵏⴽ.",
    viewAlerts: "ⵙⵙⵏ ⵉⵙⵍⴰⵏ", talkAssistant: "ⵎⵙⴰⵡⴰⴹ ⴷ ⵓⵎⵙⵙⵏ", featuredEyebrow: "ⵉⵙⵍⴰⵏ ⵉⵎⵇⵔⴰⵏ",
    featuredTitle: "ⵎⴰ ⵉⵍⵍⴰⵏ ⵙ ⵙⵙⵡⵉⵔ", allAlerts: "ⵉⵙⵍⴰⵏ ⴽⵓⵍⵍⵓ",
    featureNearTitle: "ⵉⵙⵍ ⵉⵇⵔⵉⴱ", featureNearText: "ⴼⵔⵏ ⵉⵎⵏⵣⵡⵉ ⴰⴷ ⵜⵙⵙⵏⴷ ⵉⵙⵍⴰⵏ ⵉⵏⵏⴰ ⴽ ⵉⵜⵜⵉⵏ.",
    featureLanguageTitle: "ⵙ ⵜⵙⵏⵉⵔⵜ ⵏⵏⴽ", featureLanguageText: "ⵜⴼⵔⵏⵙⵉⵙⵜ، ⵜⴰⵄⵔⴰⴱⵜ، ⵜⴰⵔⵉⴼⵉⵜ ⴷ ⵜⵎⴰⵣⵉⵖⵜ. ⵜⵣⵎⵔⴷ ⴰⴷ ⵜⵙⵏⴼⵍⴷ ⵜⵓⵔⴰ.",
    featureAssistantTitle: "ⴰⵎⵙⵙⵏ ⵉⵎⵙⵙⵉ", featureAssistantText: "ⴰⵙⵏⴰⵡ ⵉⵎⵥⵍⵉ، ⵓⵔ ⵉⵍⵍⵉ ⵓⵙⵙⵏ ⵏⵉⵖ ⴰⵙⵙⵔⵙ ⵏ ⵓⵙⵙⵏⴼ.",
    publicInfo: "ⵉⵙⵍⴰⵏ ⵉⵎⴰⵣⵉⵖⵏ", alertsTitle: "ⵉⵙⵍⴰⵏ ⵙ ⵉⵎⵏⵣⵡⴰⵏ",
    alertsLead: "ⵉⵙⵍⴰⵏ ⵉⵜⵜⵡⴰⵙⵏⴼⵍⵏ ⴷ ⵉⵜⵜⵡⴰⵙⵏⵔⴰⵏ ⵙⵙⵏⴰⵜ.",
    orientation: "ⴰⵙⵏⴰⵡ ⵏ ⵜⵏⵎⵎⵉⵔⵜ",
    pharmaciesTitle: "ⴰⵔ ⵜⴰⴼⴷ ⵜⵉⵎⵙⵙⵉⵔⵜ", pharmaciesLead: "ⵔⵣⵓ ⵅⴼ ⵜⵎⵙⵙⵉⵔⵜ، ⴰⵙⵙⵏⴼ ⵏⵉⵖ ⵜⵎⴷⵉⵏⵜ ⵉⵇⵔⵉⴱⵏ ⵏⵏⴽ.",
    demoData: "ⵉⵙⴼⴽⴰ ⵏ ⵓⵙⵙⵏ", searchPlaceholder: "ⵜⵎⴷⵉⵏⵜ، ⵜⴰⵎⵔⵜ ⵏⵉⵖ ⵉⵙⵎ ⵏ ⵜⵎⵙⵙⵉⵔⵜ", allCities: "ⵜⵉⵎⴷⵉⵏ ⴽⵓⵍⵍⵓ",
    allMedicines: "ⵉⵙⵙⵏⴼⵏ ⴽⵓⵍⵍⵓ", openNow: "ⵜⵍⵍⴰ ⵜⵓⵔⴰ", results: "ⵜⵉⵎⵙⵙⵉⵔⵉⵏ", sortDistance: "ⴰⵎⵙⵙⵏ: ⵜⴰⵎⵙⵙⵉⵔⵜ",
    open: "ⵜⵍⵍⴰ ⵜⵓⵔⴰ", closed: "ⵜⴰⵔⴰ", noResultsTitle: "ⵓⵔ ⵉⵍⵍⴰ ⵓⵎⵢⴰⴳ",
    noResultsText: "ⵜⴰⵙⵏⴰ ⴰⴷ ⵜⴳⴰ ⴰⵙⵏⵉⵎⵍ: ⵓⵔ ⵜⵍⵍⴰ ⵜⴰⵎⵙⵙⵉⵔⵜ ⵜⴰⵙⴰⵢⵢⴰⴷ. ⵜⴰⵍⴳⴰⵎⵜ ⵜⴰⵎⵙⵡⴰⵜⵜ ⵓⵔ ⵜⵙⵙⵏⴼⴰⵙ ⴽⵔⴰ ⵜⴰⵎⵙⵙⵉⵔⵜ ⵜⵓⵔⴰ.",
    assistantOnline: "ⵉⵏⵏⴰ", assistantTitle: "ⴰⵎⵙⵙⵏ ⵏ ⵓⵎⴰⵔⴰ", assistantGreeting: "ⴰⵣⵓⵍ 👋",
    assistantHelp: "ⵣⵎⵔⵖ ⴰⴷ ⴽ ⵙⵙⵏⵖ ⵉⵙⵍⴰⵏ، ⵜⵉⵎⵙⵙⵉⵔⵉⵏ ⴷ ⵓⵙⵏⴰⵡ ⴰⵎⴰⵜⴰ.",
    assistantPlaceholder: "ⴰⵔ ⵙⵙⵏⵇ ⵙⵇⵙⴰ", assistantDisclaimer: "ⴰⵎⵙⵙⵏ ⴰⴷ ⵉⵙⵙⵏ ⵖⴰⵙ ⵉⵙⵍⴰⵏ، ⵓⵔ ⵉⵙⵙⵏⴼ ⵓⵔ ⵉⵙⵙⵔⵙ. ⵎⴽ ⵜⵍⵍⴰ ⵜⵎⴽⴽⵉⵜ ⵏ ⵜⵏⵎⵎⵉⵔⵜ، ⵎⵙⴰⵡⴰⵍ ⴷ ⵓⵎⵙⵙⵏⴰⵏ.",
    send: "ⴰⵣⵏ →", help: "ⵜⵃⵡⴰⵊⴷ ⴰⵙⵏⴰⵡ?", sourcesLabel: "ⵙ ⵉⵙⵏⴰⵙⵏ ⴰⴷ",
    sourcesHint: "ⵉⵙⵏⴰⵙⵏ ⵉⵙⵙⵏⵔⴰⵏ ⵉⵙⵙⵏⵜⴰⵢⵏ ⵜⴰⵡⴰⵔⵉⵜ ⴰⴷ",
    editLabel: "ⵙⵏⴼⵍ ⵜⴰⴱⵔⴰⵜ", copyMessage: "ⵙⵙⵉⵏⵖ ⵜⴰⴱⵔⴰⵜ", cancelEdit: "ⵙⵔ", resendEdit: "ⴰⵣⵏ ⴰⵍⵙ",
    stepQuestion: "ⴰⵙⵇⵙⴰ", stepSearch: "ⴰⴱⵔⵛⵛ", stepAnswer: "ⵜⴰⵡⴰⵔⵉⵜ",
    errorEmpty: "ⴰⵔ ⵙⵙⵏⵇ ⵙⵇⵙⴰ ⵉⵏⵏⴽ ⵙⵡⴰⵢⴰⴷ.",
    errorTooLong: "ⵜⴰⴱⵔⴰⵜ ⵏⵏⴽ ⵜⴳⵣⵣⵉⴼⵜ ⵙ ⵡⴰⵜⵜⴰⵙ. 2000 ⵉⵙⴽⴽⵉⵍⵏ ⴰⴽⴽ.",
    errorUnavailable: "ⵜⴰⵎⵙⵙⵉⵔⵜ ⵓⵔ ⵜⴽⵜⵜⵉ ⴷⴰ. ⴰⵍⵙ ⵜⵉⴼⵉⵏ ⵙ ⴷⴷⴰⵡ.",
    errorTimeout: "ⵜⴰⵡⴰⵔⵉⵜ ⵜⴽⵜⵜⵉ ⵙ ⵡⴰⴽⴽⵓⴷ. ⴰⵍⵙ ⵜⵉⴼⵉⵏ ⵙ ⴷⴷⴰⵡ.",
    clearConversation: "ⵙⴼⴽ ⴰⵎⵙⴰⵡⴰⵍ", sessionExpired: "ⵉⵜⵜⵡⴰⵙⴼⴽ ⵓⵎⵙⴰⵡⴰⵍ ⴷⴼⴼⵉⵔ 15 ⵜⵉⵙⵉⵏⵉⵏ ⴷⴷⴰⵡⵏ.",
    alertsEmpty: "ⵓⵔ ⵍⵍⵉⵏ ⵉⵙⵍⴰⵏ ⵉⵜⵜⵡⴰⵙⵙⵏⴰⵏ", alertsEmptyText: "ⴰⵙⵏⵓⴱⴳ ⵉⵙⵙⵏ ⵖⴰⵙ ⵉⵙⵍⴰⵏ ⵉⵜⵜⵡⴰⵙⵙⵏⵔⴰⵏ ⵉⴷⴷⵔⵏ. ⵓⵔ ⵜⵉⵡⵉⵜ ⵜⴰⵙⵎⵉⵍⵜ ⵜⵓⵙⵔⵉⴷⵜ ⵙⴳ Pharmacy Sentinel: ⵜⴰⵙⵏⴰ ⵜⴰⵎⵙⵡⴰⵜⵜ ⵓⵔ ⵜⵙⵙⵏⴼⴰⵙ ⴽⵔⴰ ⵓⵙⵍⴰⵏ.",
    suggestions: ["ⵎⴰⵎⴽ ⴷⴷⵔⵏ ⵉⵙⵍⴰⵏ?", "ⵎⴰⵎⴽ ⴰⴷ ⵙⵙⵓⵜⵜⴳⵖ ⵉⵙⵍⴰⵏ?", "ⵎⴰⵎⴽ ⴰⴷ ⵙⵙⵏⵖ ⵜⵉⵎⵙⵙⵉⵔⵉⵏ?"],
    footerSources: "ⵉⵙⵍⴰⵏ ⵉⵎⴰⵣⵉⵖⵏ · ⵉⵙⵏⴰⵙⵏ ⵉⵙⵙⵏⵔⴰⵏ"
  }
};

// The backend already drops internal catalogue entries and untitled chunks, so
// the surviving title is the citizen-facing heading of the document itself.
function sourceLabel(source: AssistantSource): string {
  return source.title;
}

const pharmacyData: PharmacyMapItem[] = [
  { id: "PH-DEMO-01", name: "Pharmacie Al Amal", city: "Tétouan", area: "Centre-ville", distance: "0,8 km", open: true, medicines: ["Paracétamol", "Amoxicilline"], latitude: 35.5713, longitude: -5.3724 },
  { id: "PH-DEMO-02", name: "Pharmacie La Colombe", city: "Tétouan", area: "Mhannech", distance: "2,1 km", open: true, medicines: ["Paracétamol", "Insuline"], latitude: 35.5942, longitude: -5.3542 },
  { id: "PH-DEMO-03", name: "Pharmacie Rif Santé", city: "Martil", area: "Corniche", distance: "7,4 km", open: false, medicines: ["Amoxicilline", "Vitamine D"], latitude: 35.6169, longitude: -5.2752 },
  { id: "PH-DEMO-04", name: "Pharmacie Ibn Sina", city: "M'diq", area: "Centre", distance: "13,2 km", open: true, medicines: ["Vitamine D", "Paracétamol"], latitude: 35.6852, longitude: -5.3236 }
];

export default function App() {
  const [language, setLanguage] = useState<Language>("fr");
  const [view, setView] = useState<View>("home");
  const [assistantOpen, setAssistantOpen] = useState(false);
  const [message, setMessage] = useState("");
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [loading, setLoading] = useState(false);
  const [translatingId, setTranslatingId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [alerts, setAlerts] = useState<AlertItem[] | null>(null);
  const [token] = useState(getCitizenToken);
  const [zones, setZones] = useState<Zone[]>([]);
  const [subscriptions, setSubscriptions] = useState<SubscriptionDetail[]>([]);
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [accountVersion, setAccountVersion] = useState(0);
  const [subscriptionFocus, setSubscriptionFocus] = useState(0);
  const [failedTurn, setFailedTurn] = useState<{ question: string; history: ChatMessage[]; pending: string | null } | null>(null);
  const sendingRef = useRef(false);
  const t = translations[language];
  const extras = extraCopy[language];
  // Arabic-script languages read right-to-left; Latin and Tifinagh read left-to-right.
  const rtl = language === "ar" || language === "darija";

  useEffect(() => {
    document.documentElement.lang = language === "darija" ? "ar-MA" : language;
    document.documentElement.dir = rtl ? "rtl" : "ltr";
  }, [language, rtl]);

  useEffect(() => {
    let cancelled = false;
    setAlerts(null);
    fetch(`/api/v1/citizen/alerts?language=${language}`)
      .then((response) => (response.ok ? response.json() : Promise.reject(new Error("http"))))
      .then((data) => { if (!cancelled) setAlerts(Array.isArray(data) ? data : []); })
      .catch(() => { if (!cancelled) setAlerts([]); });
    return () => { cancelled = true; };
  }, [language]);

  useEffect(() => {
    let cancelled = false;
    fetch("/api/v1/citizen/zones")
      .then((response) => (response.ok ? response.json() : []))
      .then((data) => { if (!cancelled) setZones(Array.isArray(data) ? data : []); })
      .catch(() => { if (!cancelled) setZones([]); });
    return () => { cancelled = true; };
  }, []);

  // Subscriptions and notifications are scoped to this browser's token: the
  // backend refuses the read without it, so no header means an empty list here.
  useEffect(() => {
    let cancelled = false;
    const headers = { "X-Citizen-Token": token };
    Promise.all([
      fetch("/api/v1/citizen/subscriptions", { headers }).then((response) => (response.ok ? response.json() : [])).catch(() => []),
      fetch("/api/v1/citizen/notifications", { headers }).then((response) => (response.ok ? response.json() : [])).catch(() => []),
    ]).then(([subs, notes]) => {
      if (cancelled) return;
      setSubscriptions(Array.isArray(subs) ? subs : []);
      setNotifications(Array.isArray(notes) ? notes : []);
    });
    return () => { cancelled = true; };
  }, [token, accountVersion]);

  useEffect(() => {
    if (messages.length === 0) return;
    const timer = window.setTimeout(() => { setMessages([]); setError(t.sessionExpired); }, SESSION_TIMEOUT_MS);
    return () => window.clearTimeout(timer);
  }, [messages, loading, t.sessionExpired]);

  function reloadAccount() { setAccountVersion((value) => value + 1); }
  function clearConversation() { setMessages([]); setError(null); setFailedTurn(null); }

  function describeFailure(cause: unknown) {
    return cause instanceof DOMException && cause.name === "AbortError" ? t.errorTimeout : t.errorUnavailable;
  }

  async function ask(question: string, history: ChatMessage[], pending: string | null) {
    const controller = new AbortController();
    const timer = window.setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
    try {
      const response = await fetch("/api/v1/citizen/assistant/chat", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          message: question,
          language,
          history: history.slice(-8).map(({ role, text }) => ({ role, text })),
          pending,
        }),
        signal: controller.signal,
      });
      if (!response.ok) throw new Error("http");
      const data = await response.json();
      return {
        text: typeof data.message === "string" && data.message.trim() ? data.message : t.assistantHelp,
        sources: (Array.isArray(data.sources) ? data.sources : []) as AssistantSource[],
        pending: typeof data.pending === "string" ? data.pending : null,
        action: typeof data.action === "string" ? data.action : null,
        suggestions: (Array.isArray(data.suggestions) ? data.suggestions : []).filter((item: unknown): item is string => typeof item === "string" && item.trim() !== ""),
        language: typeof data.language === "string" ? data.language : null,
      };
    } finally {
      window.clearTimeout(timer);
    }
  }

  function pendingOf(history: ChatMessage[]) {
    const last = history[history.length - 1];
    return last?.role === "assistant" ? last.pending ?? null : null;
  }

  async function sendQuestion(question: string) {
    // A ref, not the state, blocks the second click of a double-click (or a
    // repeated Enter) before React has re-rendered the disabled button.
    if (sendingRef.current) return;
    const trimmed = question.trim();
    if (!trimmed) { setError(t.errorEmpty); return; }
    if (trimmed.length > MAX_MESSAGE_LENGTH) { setError(t.errorTooLong); return; }
    setError(null);
    setFailedTurn(null);
    const history = messages;
    const userMessage: ChatMessage = { id: Date.now(), role: "user", text: trimmed, sources: [] };
    setMessage("");
    setMessages([...history, userMessage]);
    setLoading(true);
    sendingRef.current = true;
    try {
      const reply = await ask(trimmed, history, pendingOf(history));
      setMessages((current) => [...current, { id: Date.now() + Math.random(), role: "assistant", ...reply, question: trimmed }]);
    } catch (cause) {
      // Keep the sent bubble visible and remember the turn so "Réessayer" can
      // retry it without creating a duplicate, and leave any new draft intact.
      setFailedTurn({ question: trimmed, history, pending: pendingOf(history) });
      setError(describeFailure(cause));
    } finally { setLoading(false); sendingRef.current = false; }
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    void sendQuestion(message);
  }

  async function retry() {
    if (sendingRef.current || !failedTurn) return;
    setError(null);
    setLoading(true);
    sendingRef.current = true;
    try {
      const reply = await ask(failedTurn.question, failedTurn.history, failedTurn.pending);
      setMessages((current) => [...current, { id: Date.now() + Math.random(), role: "assistant", ...reply, question: failedTurn.question }]);
      setFailedTurn(null);
    } catch (cause) {
      setError(describeFailure(cause));
    } finally { setLoading(false); sendingRef.current = false; }
  }

  // A correction replaces the message and everything after it; the request only
  // sees the turns that precede the edited message.
  async function resendEdited(entryId: number, question: string) {
    if (sendingRef.current) return false;
    const index = messages.findIndex((entry) => entry.id === entryId);
    if (index < 0) return false;
    const trimmed = question.trim();
    if (!trimmed) { setError(t.errorEmpty); return false; }
    if (trimmed.length > MAX_MESSAGE_LENGTH) { setError(t.errorTooLong); return false; }
    const original = messages;
    const prefix = original.slice(0, index);
    const edited: ChatMessage = { id: entryId, role: "user", text: trimmed, sources: [] };
    setError(null);
    setMessages([...prefix, edited]);
    setLoading(true);
    sendingRef.current = true;
    try {
      const reply = await ask(trimmed, prefix, pendingOf(prefix));
      setMessages([...prefix, edited, { id: Date.now() + Math.random(), role: "assistant", ...reply, question: trimmed }]);
      return true;
    } catch (cause) {
      setMessages(original);
      setError(describeFailure(cause));
      return false;
    } finally { setLoading(false); sendingRef.current = false; }
  }
  // A mini-click replaces the reply it belongs to: no new user bubble, no
  // duplicate assistant bubble, and the question that produced it is re-asked
  // in the target language and script.
  async function translateReply(entryId: number, target: TranslateTarget) {
    if (sendingRef.current || translatingId !== null) return;
    const index = messages.findIndex((entry) => entry.id === entryId);
    const entry = index >= 0 ? messages[index] : null;
    if (!entry || !entry.question) return;
    setError(null);
    setTranslatingId(entryId);
    sendingRef.current = true;
    try {
      const reply = await ask(TRANSLATE_INSTRUCTIONS[target], messages.slice(0, index), null);
      setMessages((current) => current.map((item) => (item.id === entryId ? { ...item, ...reply } : item)));
    } catch (cause) {
      setError(describeFailure(cause));
    } finally {
      setTranslatingId(null);
      sendingRef.current = false;
    }
  }

  function navigate(next: View) { setView(next); window.scrollTo({ top: 0, behavior: "smooth" }); }
  function openAction(action: string) {
    // The open assistant would overlay the page on narrow screens: close it so
    // the destination (list or form) stays reachable.
    setAssistantOpen(false);
    if (action === "open_subscriptions") {
      setView("alerts");
      setSubscriptionFocus((value) => value + 1);
      return;
    }
    navigate(action === "open_pharmacies" ? "pharmacies" : "alerts");
  }

  return <main className="app" dir={rtl ? "rtl" : "ltr"}>
    <header className="topbar"><button className="brand" onClick={() => navigate("home")} aria-label="Maroc Smart Health Nation accueil"><span className="brand-mark"><svg viewBox="0 0 40 40" aria-hidden="true"><path d="M20 34S7 26 7 16a7 7 0 0 1 13-4 7 7 0 0 1 13 4c0 10-13 18-13 18Z" fill="none" stroke="currentColor" strokeWidth="2.4"/><path d="M20 11v12M14 17h12" stroke="#efb957" strokeWidth="2.4" strokeLinecap="round"/></svg></span><span>MAROC SMART<br /><b>HEALTH NATION</b></span></button><nav className="desktop-nav" aria-label="Navigation principale"><button className={view === "home" ? "active" : ""} aria-current={view === "home" ? "page" : undefined} onClick={() => navigate("home")}>{t.home}</button><button className={view === "alerts" ? "active" : ""} aria-current={view === "alerts" ? "page" : undefined} onClick={() => navigate("alerts")}>{t.alerts}</button><button className={view === "pharmacies" ? "active" : ""} aria-current={view === "pharmacies" ? "page" : undefined} onClick={() => navigate("pharmacies")}>{t.pharmacies}</button></nav><select value={language} onChange={(event) => setLanguage(event.target.value as Language)} aria-label="Choisir la langue"><option value="fr">Français</option><option value="ar">العربية</option><option value="darija">Darija</option><option value="zgh">ⵜⴰⵎⴰⵣⵉⵖⵜ</option></select></header>
    {view === "home" && <Home t={t} navigate={navigate} alerts={alerts} onOpenAssistant={() => setAssistantOpen(true)} />}
    {view === "alerts" && <Alerts t={t} language={language} alerts={alerts} token={token} zones={zones} subscriptions={subscriptions} notifications={notifications} reloadAccount={reloadAccount} focusSignal={subscriptionFocus} />}
    {view === "pharmacies" && <Pharmacies t={t} />}
    <AssistantWidget open={assistantOpen} setOpen={setAssistantOpen} t={t} extras={extras} message={message} setMessage={setMessage} messages={messages} loading={loading} error={error} clear={clearConversation} submit={submit} onEdit={resendEdited} onRetry={retry} canRetry={failedTurn !== null && !loading} onAction={openAction} onQuickReply={(text) => void sendQuestion(text)} onTranslate={translateReply} translatingId={translatingId} />
    <footer><span>MAROC SMART HEALTH NATION</span><span>{t.footerSources}</span></footer>
  </main>;
}

function Home({ t, navigate, alerts, onOpenAssistant }: { t: Copy; navigate: (view: View) => void; alerts: AlertItem[] | null; onOpenAssistant: () => void }) {
  return <><section className="hero"><div className="hero-copy"><p className="eyebrow">{t.heroEyebrow}</p><h1>{t.heroTitle}</h1><p className="hero-subtitle">{t.heroSubtitle}</p><div className="hero-actions"><button className="primary" onClick={() => navigate("alerts")}>{t.viewAlerts} <span>→</span></button><button className="text-button" onClick={onOpenAssistant}>{t.talkAssistant} <span>↗</span></button></div></div><div className="hero-art" aria-label={t.heroTitle}><img src="/hero-citizen.png" alt="Citoyenne devant une pharmacie au Maroc" /><div className="hero-image-overlay" /><div className="hero-image-badge"><span>✦</span><div><b>Smart Health</b><small>À votre écoute</small></div></div></div></section><section className="section intro"><div><p className="eyebrow">{t.featuredEyebrow}</p><h2>{t.featuredTitle}</h2></div><button className="outline" onClick={() => navigate("alerts")}>{t.allAlerts} →</button></section><AlertCards t={t} alerts={alerts} /><section className="section feature-strip"><div><span className="feature-icon">⌖</span><h3>{t.featureNearTitle}</h3><p>{t.featureNearText}</p></div><div><span className="feature-icon">✦</span><h3>{t.featureLanguageTitle}</h3><p>{t.featureLanguageText}</p></div><div><span className="feature-icon">◌</span><h3>{t.featureAssistantTitle}</h3><p>{t.featureAssistantText}</p></div></section></>;
}

function severityTone(severity: string) { return /crit|high|urgent|important/i.test(severity) ? "amber" : "blue"; }

function AlertCards({ t, alerts }: { t: Copy; alerts: AlertItem[] | null }) {
  if (!alerts || alerts.length === 0) {
    return <section className="alert-grid"><div className="no-results"><span>⌖</span><b>{t.alertsEmpty}</b><p>{t.alertsEmptyText}</p></div></section>;
  }
  return <section className="alert-grid">{alerts.map((alert) => <article className={`alert-card ${severityTone(alert.severity)}`} key={alert.alert_id}><span className="pill">{alert.severity}</span><p className="location">{alert.province_code}</p><h3>{alert.title}</h3><p>{alert.message}</p></article>)}</section>;
}

function Alerts({ t, language, alerts, token, zones, subscriptions, notifications, reloadAccount, focusSignal }: { t: Copy; language: Language; alerts: AlertItem[] | null; token: string; zones: Zone[]; subscriptions: SubscriptionDetail[]; notifications: NotificationItem[]; reloadAccount: () => void; focusSignal: number }) {
  const extras = extraCopy[language];
  function scrollToForm() { document.getElementById("subscription-form")?.scrollIntoView({ behavior: "smooth", block: "start" }); }
  return (
    <section className="page">
      <p className="eyebrow">{t.publicInfo}</p>
      <h1>{t.alertsTitle}</h1>
      <p className="lead">{t.alertsLead}</p>
      <div className="alerts-toolbar"><button className="primary" type="button" onClick={scrollToForm}>{extras.subscribeCta}</button></div>
      {!alerts || alerts.length === 0
        ? <div className="no-results"><span>⌖</span><b>{t.alertsEmpty}</b><p>{t.alertsEmptyText}</p></div>
        : <div className="alert-list">{alerts.map((alert) => <article className={`list-card ${severityTone(alert.severity)}`} key={alert.alert_id}><div className="list-icon">!</div><div><span className="pill">{alert.severity}</span><p className="location">{alert.province_code}</p><h2>{alert.title}</h2><p>{alert.message}</p></div></article>)}</div>}
      <SubscriptionPanel language={language} token={token} zones={zones} subscriptions={subscriptions} notifications={notifications} reloadAccount={reloadAccount} focusSignal={focusSignal} />
    </section>
  );
}

function SubscriptionPanel({ language, token, zones, subscriptions, notifications, reloadAccount, focusSignal }: { language: Language; token: string; zones: Zone[]; subscriptions: SubscriptionDetail[]; notifications: NotificationItem[]; reloadAccount: () => void; focusSignal: number }) {
  const extras = extraCopy[language];
  const [zone, setZone] = useState("");
  const [lang, setLang] = useState<Language>(language);
  const [channel, setChannel] = useState<Channel>("web");
  const [destination, setDestination] = useState("");
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorText, setErrorText] = useState<string | null>(null);
  const [created, setCreated] = useState<{ status: string; zone: string; language: Language; channel: Channel } | null>(null);
  const [demoOutcome, setDemoOutcome] = useState<"sent" | "empty" | null>(null);
  const busyRef = useRef(false);
  const sectionRef = useRef<HTMLElement>(null);
  const zoneRef = useRef<HTMLSelectElement>(null);

  useEffect(() => { setLang(language); }, [language]);
  useEffect(() => { setDemoOutcome(null); }, [subscriptions.length]);
  useEffect(() => {
    if (focusSignal <= 0) return;
    sectionRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    zoneRef.current?.focus();
  }, [focusSignal]);

  const channelOptions: { value: Channel; label: string }[] = [
    { value: "web", label: extras.channelWeb },
    { value: "sms", label: extras.channelSms },
    { value: "email", label: extras.channelEmail },
    { value: "push", label: extras.channelPush },
  ];

  // The status shown to the citizen always comes from the server response.
  const statusLabel = (status: string) =>
    status === "ACTIVE" ? extras.subscriptionActive
      : status === "PENDING_VERIFICATION" ? extras.subscriptionPending
        : status;

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (busyRef.current) return;
    setFeedback(null); setErrorText(null);
    if (!zone) { setErrorText(extras.zoneRequired); return; }
    let dest = destination.trim();
    if (channel === "web") dest = zoneName(zones, zone, lang);
    if (channel === "email" && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(dest)) { setErrorText(extras.emailInvalid); return; }
    if ((channel === "sms" || channel === "push") && dest.replace(/\D/g, "").length < 6) { setErrorText(extras.coordinatesInvalid); return; }
    if (dest.length < 3 || dest.length > 255) { setErrorText(extras.coordinatesInvalid); return; }
    busyRef.current = true; setBusy(true);
    try {
      const response = await fetch("/api/v1/citizen/subscriptions", {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-Citizen-Token": token },
        body: JSON.stringify({ language: lang, province_code: zone, channel, destination: dest }),
      });
      if (!response.ok) throw new Error("http");
      const data = await response.json();
      setCreated({ status: typeof data.status === "string" ? data.status : "", zone, language: lang, channel });
      setFeedback(extras.subscriptionCreated);
      setDestination("");
      reloadAccount();
    } catch {
      // The zone/language/channel choices stay in place so the citizen can retry.
      setErrorText(extras.subscriptionError);
    } finally {
      busyRef.current = false; setBusy(false);
    }
  }

  async function unsubscribe(id: string) {
    if (!window.confirm(extras.unsubscribeConfirm)) return;
    try {
      const response = await fetch(`/api/v1/citizen/subscriptions/${id}`, { method: "DELETE", headers: { "X-Citizen-Token": token } });
      if (response.ok || response.status === 404) reloadAccount();
    } catch { /* keep the current view */ }
  }

  async function runDemo() {
    const targetZone = subscriptions[0]?.province_code ?? (zone || "TET");
    setDemoOutcome(null);
    try {
      // A stable alert_id per zone turns a replay into a no-op thanks to the
      // backend dedup, which is exactly what the demo is meant to show.
      const response = await fetch("/api/v1/citizen/channels/notifications", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ alert_id: `demo-${targetZone.toLowerCase()}-heat`, province_code: targetZone, title: extras.demoAlertTitle, message: extras.demoAlertMessage }),
      });
      if (!response.ok) return;
      const events = await response.json().catch(() => []);
      // An empty dispatch means no active subscription matched the zone: say so
      // instead of claiming a test alert was sent.
      setDemoOutcome(Array.isArray(events) && events.length > 0 ? "sent" : "empty");
      reloadAccount();
    } catch { /* no-op */ }
  }

  return (
    <div className="subscription-stack">
      <section className="sub-card" id="subscription-form" ref={sectionRef} aria-labelledby="sub-title">
        <h2 id="sub-title">{extras.subscriptionTitle}</h2>
        <p className="sub-lead">{extras.subscriptionLead}</p>
        <form className="sub-form" onSubmit={onSubmit}>
          <label>{extras.zone}
            <select ref={zoneRef} value={zone} onChange={(event) => setZone(event.target.value)}>
              <option value="">{extras.zonePlaceholder}</option>
              {zones.map((item) => <option value={item.code} key={item.code}>{item.names[lang] ?? item.names.fr ?? item.code}</option>)}
            </select>
            <small className="field-note">{extras.zoneDemoNote}</small>
          </label>
          <label>{extras.languageField}
            <select value={lang} onChange={(event) => setLang(event.target.value as Language)}>
              {(Object.keys(languageNames) as Language[]).map((code) => <option value={code} key={code}>{languageNames[code]}</option>)}
            </select>
          </label>
          <label>{extras.channel}
            <select value={channel} onChange={(event) => setChannel(event.target.value as Channel)}>
              {channelOptions.map((option) => <option value={option.value} key={option.value}>{option.label}</option>)}
            </select>
          </label>
          {channel !== "web" && (
            <label className="sub-wide">{extras.destination}
              <input type={channel === "email" ? "email" : "tel"} value={destination} onChange={(event) => setDestination(event.target.value)} placeholder={extras.destinationPlaceholder} />
            </label>
          )}
          {channel === "web" && <p className="sub-hint sub-wide">{extras.destinationHint}</p>}
          <div className="sub-actions sub-wide">
            <button className="primary" type="submit" disabled={busy}>{busy ? extras.submitting : extras.confirmSubscription}</button>
          </div>
          {errorText && <p className="sub-error sub-wide" role="alert">{errorText}</p>}
          {feedback && created && (
            <div className="sub-confirm sub-wide" role="status">
              <b>{feedback}</b>
              <span>{statusLabel(created.status)}</span>
              <span>{zoneName(zones, created.zone, created.language)} · {languageNames[created.language]} · {channelLabel(created.channel, extras)}</span>
            </div>
          )}
        </form>
      </section>

      <section className="sub-card" aria-labelledby="sub-my-title">
        <h2 id="sub-my-title">{extras.mySubscriptions}</h2>
        {subscriptions.length === 0
          ? <p className="sub-empty">{extras.noSubscription}</p>
          : <ul className="sub-list">{subscriptions.map((item) => (
              <li key={item.subscription_id}>
                <div>
                  <b>{zoneName(zones, item.province_code, language)}</b>
                  <span>{languageNames[item.language as Language] ?? item.language} · {channelLabel(item.channel, extras)}</span>
                  <span className="sub-status">{statusLabel(item.status)}</span>
                </div>
                <button type="button" className="sub-unsubscribe" onClick={() => void unsubscribe(item.subscription_id)}>{extras.unsubscribe}</button>
              </li>
            ))}</ul>}
      </section>

      <section className="sub-card" aria-labelledby="sub-notif-title">
        <h2 id="sub-notif-title">{extras.myNotifications}</h2>
        {notifications.length === 0
          ? <p className="sub-empty">{extras.noNotifications}</p>
          : <ul className="notif-list">{notifications.map((item) => (
              <li key={item.event_id}>
                <div className="notif-body">
                  <p>{item.message}</p>
                  <span className="notif-meta">{channelLabel(item.channel, extras)}{item.alert_id ? ` · ${item.alert_id}` : ""}</span>
                </div>
                {item.status === "SIMULATED" && <span className="sim-badge">{extras.simulated}</span>}
              </li>
            ))}</ul>}
      </section>

      <section className="sub-card demo-card" aria-labelledby="demo-title">
        <h2 id="demo-title">{extras.demoTitle}</h2>
        <p className="sub-lead">{extras.demoText}</p>
        <button type="button" className="outline" onClick={() => void runDemo()}>{extras.demoButton}</button>
        {demoOutcome === "sent" && <p className="sub-hint" role="status">{extras.demoDone}</p>}
        {demoOutcome === "empty" && <p className="sub-hint" role="status">{extras.demoEmpty}</p>}
      </section>
    </div>
  );
}

function Pharmacies({ t }: { t: Copy }) {
  const [query, setQuery] = useState(""); const [city, setCity] = useState(t.allCities); const [medicine, setMedicine] = useState(t.allMedicines); const [openOnly, setOpenOnly] = useState(false); const [selectedId, setSelectedId] = useState(pharmacyData[0].id);
  useEffect(() => { setCity(t.allCities); setMedicine(t.allMedicines); }, [t]);
  const pharmacies = pharmacyData.filter((pharmacy) => { const search = query.toLowerCase(); return (!search || `${pharmacy.name} ${pharmacy.city} ${pharmacy.area}`.toLowerCase().includes(search)) && (city === t.allCities || pharmacy.city === city) && (medicine === t.allMedicines || pharmacy.medicines.includes(medicine)) && (!openOnly || pharmacy.open); });
  const selected = pharmacyData.find((pharmacy) => pharmacy.id === selectedId) ?? pharmacies[0];
  return <section className="map-page"><div className="map-heading"><div><p className="eyebrow">{t.orientation}</p><h1>{t.pharmaciesTitle}</h1><p>{t.pharmaciesLead}</p></div><span className="demo-badge">{t.demoData}</span></div><div className="map-search"><span className="search-icon">⌕</span><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder={t.searchPlaceholder} /><span className="search-divider" /><select value={city} onChange={(event) => setCity(event.target.value)}><option>{t.allCities}</option><option>Tétouan</option><option>Martil</option><option>M'diq</option></select><select value={medicine} onChange={(event) => setMedicine(event.target.value)}><option>{t.allMedicines}</option><option>Paracétamol</option><option>Amoxicilline</option><option>Insuline</option><option>Vitamine D</option></select><button className={openOnly ? "filter-toggle selected" : "filter-toggle"} onClick={() => setOpenOnly(!openOnly)}>{t.openNow}</button></div><div className="map-layout"><aside className="pharmacy-results"><div className="results-header"><b>{pharmacies.length} {t.results}</b><span>{t.sortDistance}</span></div>{pharmacies.map((pharmacy) => <button className={selected?.id === pharmacy.id ? "pharmacy-result selected" : "pharmacy-result"} key={pharmacy.id} onClick={() => setSelectedId(pharmacy.id)}><div className="pharmacy-photo">✚</div><div className="pharmacy-content"><div className="result-top"><b>{pharmacy.name}</b><span>{pharmacy.distance}</span></div><p>{pharmacy.area}, {pharmacy.city}</p><span className={pharmacy.open ? "open-status" : "closed-status"}>{pharmacy.open ? t.open : t.closed}</span><small>{pharmacy.medicines.slice(0, 2).join(" · ")}</small></div></button>)}{pharmacies.length === 0 && <div className="no-results"><span>⌖</span><b>{t.noResultsTitle}</b><p>{t.noResultsText}</p></div>}</aside><PharmacyMap pharmacies={pharmacies} selectedId={selected?.id} onSelect={setSelectedId} openLabel={t.open} closedLabel={t.closed} /><div className="map-visual" aria-hidden="true"><div className="map-grid-lines" /></div></div></section>;
}

function renderInline(text: string): ReactNode[] {
  return text.split(/(\*\*[^*]+\*\*|__[^_]+__)/g).filter(Boolean).map((part, index) =>
    part.startsWith("**") || part.startsWith("__") ? <b key={index}>{part.slice(2, -2)}</b> : <Fragment key={index}>{part}</Fragment>
  );
}

function renderMessage(text: string): ReactNode {
  const lines = text.split("\n").map((line) => line.trim()).filter(Boolean);
  const blocks: ReactNode[] = [];
  let bullets: string[] = [];
  let numbered: string[] = [];
  const flush = (key: number) => {
    if (bullets.length) {
      blocks.push(<ul key={`ul-${key}`}>{bullets.map((item, index) => <li key={index}>{renderInline(item)}</li>)}</ul>);
      bullets = [];
    }
    if (numbered.length) {
      blocks.push(<ol key={`ol-${key}`}>{numbered.map((item, index) => <li key={index}>{renderInline(item)}</li>)}</ol>);
      numbered = [];
    }
  };
  lines.forEach((line, index) => {
    const bullet = line.match(/^[-*•]\s+(.*)$/);
    if (bullet) { bullets.push(bullet[1]); return; }
    const ordered = line.match(/^\d{1,2}[.)]\s+(.*)$/);
    if (ordered) { numbered.push(ordered[1]); return; }
    flush(index);
    const heading = line.match(/^#{1,6}\s+(.*)$/);
    if (heading) { blocks.push(<p className="message-heading" key={index}>{renderInline(heading[1])}</p>); return; }
    blocks.push(<p key={index}>{renderInline(line)}</p>);
  });
  flush(lines.length);
  return blocks;
}

function actionLabel(action: string, extras: ExtraCopy): string {
  if (action === "open_subscriptions") return extras.openSubscriptions;
  if (action === "open_pharmacies") return extras.openPharmacies;
  return extras.openAlerts;
}

// The four mini-clicks under a reply re-ask the question that produced it in
// another language. The backend rebuilds the answer from the validated sheets
// of that language, so nothing is machine-translated without a source.
const TRANSLATE_TARGETS: { key: TranslateTarget; label: string }[] = [
  { key: "fr", label: "FR" },
  { key: "ar", label: "العربية" },
  { key: "darija", label: "الدارجة" },
  { key: "zgh", label: "ⵜⴰⵎⴰⵣⵉⵖⵜ" },
];
const TRANSLATE_INSTRUCTIONS: Record<TranslateTarget, string> = {
  fr: "Réponds en français.",
  ar: "Réponds en arabe.",
  darija: "Réponds en darija en lettres arabes.",
  zgh: "Réponds en amazigh.",
};

// Text-to-speech runs entirely in the browser: the reply never leaves the
// page. Only variants with a matching system voice are offered; darija written
// in Latin letters and Tamazight are hidden because a French/Arabic voice would
// read them wrongly, which is worse than no audio at all.
function speechLocale(language: string | null | undefined): string | null {
  switch (language) {
    case "fr": return "fr-FR";
    case "ar": return "ar-SA";
    case "darija": return "ar-MA";
    default: return null;
  }
}

function pickVoice(voices: SpeechSynthesisVoice[], locale: string): SpeechSynthesisVoice | null {
  const exact = voices.find((voice) => voice.lang.toLowerCase() === locale.toLowerCase());
  if (exact) return exact;
  const prefix = locale.slice(0, 2).toLowerCase();
  return voices.find((voice) => voice.lang.toLowerCase().startsWith(prefix)) ?? null;
}

// Markdown markers are read aloud as noise ("étoile étoile"), so the utterance
// uses the plain text while the bubble keeps its formatting.
function spokenText(text: string): string {
  return text
    .replace(/^\s*#{1,6}\s+/gm, "")
    .replace(/^\s*[-*•]\s+/gm, "")
    .replace(/^\s*\d{1,2}[.)]\s+/gm, "")
    .replace(/\*\*|__/g, "")
    .trim();
}

function AssistantWidget({ open, setOpen, t, extras, message, setMessage, messages, loading, error, clear, submit, onEdit, onRetry, canRetry, onAction, onQuickReply, onTranslate, translatingId }: { open: boolean; setOpen: (value: boolean) => void; t: Copy; extras: ExtraCopy; message: string; setMessage: (value: string) => void; messages: ChatMessage[]; loading: boolean; error: string | null; clear: () => void; submit: (event: FormEvent) => void; onEdit: (entryId: number, question: string) => Promise<boolean>; onRetry: () => void; canRetry: boolean; onAction: (action: string) => void; onQuickReply: (text: string) => void; onTranslate: (entryId: number, target: TranslateTarget) => void; translatingId: number | null }) {
  const [expanded, setExpanded] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editDraft, setEditDraft] = useState("");
  const [voices, setVoices] = useState<SpeechSynthesisVoice[]>([]);
  const [speakingId, setSpeakingId] = useState<number | null>(null);
  const threadRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const editRef = useRef<HTMLTextAreaElement>(null);
  // Chrome populates the voice list asynchronously, so the list is read once
  // and again on every "voiceschanged" event.
  useEffect(() => {
    if (typeof window === "undefined" || !("speechSynthesis" in window)) return;
    const load = () => setVoices(window.speechSynthesis.getVoices());
    load();
    window.speechSynthesis.addEventListener("voiceschanged", load);
    return () => {
      window.speechSynthesis.removeEventListener("voiceschanged", load);
      window.speechSynthesis.cancel();
    };
  }, []);
  useEffect(() => {
    if (!open) return;
    const thread = threadRef.current;
    if (thread) thread.scrollTop = thread.scrollHeight;
  }, [messages, loading, open]);
  useEffect(() => { if (open) inputRef.current?.focus(); }, [open]);
  useEffect(() => {
    const node = inputRef.current;
    if (!node) return;
    node.style.height = "auto";
    node.style.height = `${Math.min(node.scrollHeight, 150)}px`;
  }, [message, open]);
  useEffect(() => { if (editingId !== null) editRef.current?.focus(); }, [editingId]);
  const steps = [t.stepQuestion, t.stepSearch, t.stepAnswer];
  // Quick replies belong to the pending turn only: an older assistant message
  // keeps its stored pending flag after the citizen has already answered it.
  const lastId = messages[messages.length - 1]?.id;

  function stopEdit() { setEditingId(null); setEditDraft(""); }

  function toggleSpeak(entry: ChatMessage) {
    if (typeof window === "undefined" || !("speechSynthesis" in window)) return;
    const synth = window.speechSynthesis;
    if (speakingId === entry.id) { synth.cancel(); setSpeakingId(null); return; }
    const locale = speechLocale(entry.language);
    if (!locale) return;
    const voice = pickVoice(synth.getVoices(), locale);
    if (!voice) return;
    synth.cancel();
    const utterance = new SpeechSynthesisUtterance(spokenText(entry.text));
    utterance.voice = voice;
    utterance.lang = voice.lang || locale;
    const stop = () => setSpeakingId((current) => (current === entry.id ? null : current));
    utterance.onend = stop;
    utterance.onerror = stop;
    setSpeakingId(entry.id);
    synth.speak(utterance);
  }
  async function resend(entryId: number) {
    const ok = await onEdit(entryId, editDraft);
    if (ok) stopEdit();
  }

  return (
    <div className="assistant-widget">
      {open && (
        <section className={expanded ? "assistant-panel expanded" : "assistant-panel"} aria-label={t.assistantTitle}>
          <header className="assistant-panel-header">
            <div className="assistant-identity">
              <span className="status-dot" aria-hidden="true" />
              <div>
                <span className="assistant-status">{t.assistantOnline}</span>
                <h2>{t.assistantTitle}</h2>
              </div>
            </div>
            <div className="assistant-panel-actions">
              <button type="button" className="clear-assistant" onClick={clear} aria-label={t.clearConversation} title={t.clearConversation}>⌫</button>
              <button type="button" className="expand-assistant" onClick={() => setExpanded(!expanded)} aria-label={expanded ? extras.restoreAssistant : extras.expandAssistant} title={expanded ? extras.restoreAssistant : extras.expandAssistant}>{expanded ? "⤡" : "⤢"}</button>
              <button type="button" className="close-assistant" onClick={() => setOpen(false)} aria-label={extras.closeAssistant} title={extras.closeAssistant}>×</button>
            </div>
          </header>
          <div className="assistant-thread" ref={threadRef} aria-live="polite">
            <div className="chat-welcome">
              <span className="avatar" aria-hidden="true">✦</span>
              <div><b>{t.assistantGreeting}</b><p>{t.assistantHelp}</p></div>
            </div>
            {messages.length === 0 && (
              <div className="chat-suggestions">
                {t.suggestions.map((suggestion) => <button type="button" key={suggestion} onClick={() => onQuickReply(suggestion)}>{suggestion}</button>)}
              </div>
            )}
            {messages.map((entry) => {
              const cited = Array.from(new Map(entry.sources.map((source) => [source.document_id, source])).values());
              const editing = editingId === entry.id;
              const speech = entry.role === "assistant" ? speechLocale(entry.language) : null;
              const voice = speech ? pickVoice(voices, speech) : null;
              const speakTitle = voice
                ? (speakingId === entry.id ? extras.stopListening : extras.listen)
                : extras.voiceUnavailable;
              return (
                <div className={`chat-message ${entry.role}`} key={entry.id}>
                  {entry.role === "user" && editing ? (
                    <div className="message-edit">
                      <textarea
                        ref={editRef}
                        value={editDraft}
                        onChange={(event) => setEditDraft(event.target.value)}
                        onKeyDown={(event) => {
                          if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) { event.preventDefault(); void resend(entry.id); }
                          if (event.key === "Escape") stopEdit();
                        }}
                        rows={2}
                        aria-label={t.editLabel}
                      />
                      <div className="message-edit-actions">
                        <button type="button" className="message-action" onClick={stopEdit}>{t.cancelEdit}</button>
                        <button type="button" className="message-action resend" disabled={loading || !editDraft.trim()} onClick={() => void resend(entry.id)}>{t.resendEdit}</button>
                      </div>
                    </div>
                  ) : (
                    <div className="message-body">{renderMessage(entry.text)}</div>
                  )}
                  {entry.role === "assistant" && cited.length > 0 && (
                    <details className="assistant-sources">
                      <summary title={t.sourcesHint}>{t.sourcesLabel} ({cited.length})</summary>
                      <ul>{cited.map((source) => <li key={source.document_id}>{sourceLabel(source)}</li>)}</ul>
                    </details>
                  )}
                  {entry.role === "assistant" && entry.action && entry.pending !== "alerts_choice" && (
                    <button type="button" className="chat-subscriptions" onClick={() => onAction(entry.action!)}>{actionLabel(entry.action, extras)}</button>
                  )}
                  {entry.role === "assistant" && entry.id === lastId && entry.pending !== "alerts_choice" && (entry.suggestions?.length ?? 0) > 0 && (
                    <div className="chat-follow-ups">
                      {entry.suggestions!.map((suggestion) => (
                        <button type="button" key={suggestion} disabled={loading} onClick={() => onQuickReply(suggestion)}>{suggestion}</button>
                      ))}
                    </div>
                  )}
                  {entry.role === "assistant" && entry.pending === "alerts_choice" && entry.id === lastId && (
                    <div className="chat-quick-replies">
                      <button type="button" disabled={loading} onClick={() => onQuickReply(extras.choiceConsult)}>{extras.choiceConsult}</button>
                      <button type="button" disabled={loading} onClick={() => onQuickReply(extras.choiceSubscribe)}>{extras.choiceSubscribe}</button>
                      <button type="button" disabled={loading} onClick={() => onQuickReply(extras.choiceBoth)}>{extras.choiceBoth}</button>
                    </div>
                  )}
                  {entry.role === "assistant" && entry.question && (
                    <div className="chat-translate" role="group" aria-label={extras.translateLabel}>
                      {TRANSLATE_TARGETS.map((target) => (
                        <button type="button" key={target.key} disabled={loading || translatingId !== null} title={`${extras.translateLabel} — ${target.label}`} onClick={() => onTranslate(entry.id, target.key)}>{target.label}</button>
                      ))}
                      {translatingId === entry.id && <span className="chat-translate-busy" role="status">{extras.translating}</span>}
                    </div>
                  )}
                  {!editing && (
                    <div className="message-actions">
                      <button type="button" className="message-action" onClick={() => { navigator.clipboard?.writeText(entry.text).catch(() => {}); }} aria-label={t.copyMessage} title={t.copyMessage}>⧉</button>
                      {entry.role === "assistant" && speech && (
                        <button type="button" className="message-action" disabled={!voice} onClick={() => toggleSpeak(entry)} aria-label={speakTitle} title={speakTitle}>{speakingId === entry.id ? "⏹" : "🔊"}</button>
                      )}
                      {entry.role === "user" && <button type="button" className="message-action" onClick={() => { setEditingId(entry.id); setEditDraft(entry.text); }} aria-label={t.editLabel} title={t.editLabel}>✎</button>}
                    </div>
                  )}
                </div>
              );
            })}
            {loading && (
              <div className="chat-analysis" role="status" aria-live="polite">
                <p className="chat-thinking">{extras.assistantThinking}</p>
                <ol>{steps.map((step, index) => <li key={step} style={{ animationDelay: `${index * 0.8}s` }}>{step}</li>)}</ol>
                <span className="analysis-bar" aria-hidden="true" />
              </div>
            )}
            {error && (
              <div className="chat-error" role="alert">
                <span>{error}</span>
                {canRetry && <button type="button" className="chat-retry" onClick={onRetry}>{extras.retry}</button>}
              </div>
            )}
          </div>
          <form className="assistant-form" onSubmit={submit}>
            <textarea ref={inputRef} value={message} onChange={(event) => setMessage(event.target.value)} onKeyDown={(event) => { if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) { event.preventDefault(); event.currentTarget.form?.requestSubmit(); } }} placeholder={t.assistantPlaceholder} rows={1} />
            <div className="chat-footer">
              <span>{t.assistantDisclaimer}</span>
              <button className="primary" disabled={loading || !message.trim()}>{loading ? "…" : t.send}</button>
            </div>
          </form>
        </section>
      )}
      <button className={open ? "assistant-fab open" : "assistant-fab"} onClick={() => setOpen(!open)} aria-label={open ? t.assistantTitle : t.help}>
        <span aria-hidden="true">{open ? "×" : "✦"}</span>
        {!open && <b>{t.help}</b>}
      </button>
    </div>
  );
}

