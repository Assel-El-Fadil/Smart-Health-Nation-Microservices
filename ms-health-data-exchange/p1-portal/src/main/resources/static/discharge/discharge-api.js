(function (root) {
  "use strict";
  const types = ["REPORT", "PRESCRIPTION", "MEDICAL_DECISION", "INSTRUCTIONS"];
  const makeSteps = statuses => types.map((stepType, i) => ({ id: i + 1, stepType, status: statuses[i], completedAt: null, completedBy: null, updatedAt: null }));
  const fixture = (id, name, encounterId, status, statuses, blocked = false) => ({
    workflow: { id, patientIns: `INS-DEMO-00${id}`, encounterId, doctorInpe: "TEST-INPE-001", hospitalId: "HOSP-001", status },
    steps: makeSteps(statuses), name, blocked,
    context: { patient: { firstName: name.split(" ")[0], lastName: name.split(" ").slice(1).join(" "), patientIns: `INS-DEMO-00${id}` },
      encounter: { encounterId, department: "Cardiologie", admissionDate: "2026-12-01T08:00:00Z", hospitalId: "HOSP-001", doctorInpe: "TEST-INPE-001", status: "in-progress" } }
  });
  function createDemoApi() {
    let rows = [
      fixture(1, "Sara El Idrissi", "ENC-TNG-2025-0842", "PREPARING", ["PENDING", "COMPLETED", "PENDING", "COMPLETED"]),
      fixture(2, "Imane Chraïbi", "ENC-TNG-2025-0828", "WAITING_DEPARTURE", ["COMPLETED", "NOT_APPLICABLE", "COMPLETED", "COMPLETED"]),
      fixture(3, "Omar Benjelloun", "ENC-TNG-2025-0819", "PREPARING", ["PENDING", "COMPLETED", "PENDING", "COMPLETED"], true),
      fixture(4, "Mehdi Lahlou", "ENC-TNG-2025-0794", "WAITING_MEDICAL_VALIDATION", ["COMPLETED", "COMPLETED", "PENDING", "COMPLETED"])
    ];
    return {
      mode: "mock",
      async getMyDischarges() { return rows.map(({ workflow, steps, name, blocked }) => ({ workflow, steps, name, blocked })); },
      async getDischargeById(id) { const row = rows.find(item => String(item.workflow.id) === String(id)); if (!row) throw new Error("NOT_FOUND"); return row; },
      async getDischargeContext(id) { return (await this.getDischargeById(id)).context; },
      async createDischarge(encounterId) {
        if (rows.some(row => row.workflow.encounterId === encounterId)) throw new Error("ALREADY_EXISTS");
        if (encounterId !== "ENC-001") throw new Error("NOT_FOUND");
        const item = fixture(Math.max(...rows.map(row => row.workflow.id), 0) + 1, "Patient Test", encounterId, "PREPARING", types.map(() => "PENDING"));
        item.workflow.patientIns = "TEST-INS-001"; item.context.patient.patientIns = "TEST-INS-001";
        rows.push(item); return item;
      }
    };
  }
  function createApi(mode, request) {
    if (mode === "mock") return createDemoApi();
    if (mode !== "api" && mode !== "local") throw new Error("Mode de sortie non configuré.");
    return {
      mode,
      async getMyDischarges() { const page = await request("/discharge/my?size=100"); return page.content.map(workflow => ({ workflow, steps: null })); },
      getDischargeById(id) { return request(`/discharge/${encodeURIComponent(id)}`); },
      getDischargeContext(id) { return request(`/discharge/${encodeURIComponent(id)}/context`); },
      createDischarge(encounterId) { return request("/discharge", { method: "POST", body: JSON.stringify({ encounterId }) }); }
    };
  }
  root.G5DischargeApi = { createApi, createDemoApi, demoUser: Object.freeze({ displayName: "Dr Youssef Amrani", role: "MEDECIN" }) };
})(typeof window === "undefined" ? globalThis : window);
