#!/usr/bin/env node
/**
 * Import lịch trình (activities) cho các lễ hội đã có trên Firestore.
 *
 * Script chỉ cập nhật trường `activities` + `updatedAt` của document đã tồn tại,
 * không tạo lễ hội mới và không đụng các trường khác.
 *
 * Mặc định chạy thử (dry-run). Thêm --apply để ghi thật.
 *
 * Cách dùng:
 *   node tools/import_activities.mjs
 *   node tools/import_activities.mjs --apply
 */

import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const COLLECTION = "festivals";
const VN_OFFSET = "+07:00";

const args = process.argv.slice(2);
const apply = args.includes("--apply");

function argValue(name, fallback) {
  const index = args.indexOf(name);
  return index !== -1 && args[index + 1] ? args[index + 1] : fallback;
}

const activitiesPath = path.resolve(
  argValue("--file", path.join(ROOT, "tools", "festival_activities.json"))
);
const keyPath = path.resolve(
  argValue("--key", process.env.GOOGLE_APPLICATION_CREDENTIALS
    || path.join(ROOT, "tools", "serviceAccountKey.json"))
);
const googleServicesPath = path.join(ROOT, "app", "google-services.json");

function readJson(filePath) {
  return JSON.parse(fs.readFileSync(filePath, "utf8"));
}

function resolveKeyPath() {
  if (fs.existsSync(keyPath)) return keyPath;
  const toolsDir = path.join(ROOT, "tools");
  try {
    for (const file of fs.readdirSync(toolsDir)) {
      if (!file.endsWith(".json")) continue;
      const candidate = path.join(toolsDir, file);
      try {
        const json = readJson(candidate);
        if (json.type === "service_account" && json.private_key && json.client_email) {
          return candidate;
        }
      } catch {
        // Bỏ qua file JSON không hợp lệ.
      }
    }
  } catch {
    // Thư mục tools chưa tồn tại.
  }
  return keyPath;
}

function normalizeName(value) {
  return String(value || "")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D")
    .toLowerCase()
    .trim();
}

function base64url(input) {
  return Buffer.from(input).toString("base64url");
}

async function getAccessToken(serviceAccount) {
  const now = Math.floor(Date.now() / 1000);
  const header = { alg: "RS256", typ: "JWT" };
  const payload = {
    iss: serviceAccount.client_email,
    scope: "https://www.googleapis.com/auth/datastore",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  };
  const unsigned = `${base64url(JSON.stringify(header))}.${base64url(JSON.stringify(payload))}`;
  const signer = crypto.createSign("RSA-SHA256");
  signer.update(unsigned);
  const signature = signer.sign(serviceAccount.private_key, "base64url");

  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: `${unsigned}.${signature}`,
    }),
  });
  if (!response.ok) {
    throw new Error(`Lấy access token thất bại (${response.status}): ${await response.text()}`);
  }
  return (await response.json()).access_token;
}

function toFirestoreValue(value) {
  if (value === null || value === undefined) return { nullValue: null };
  if (typeof value === "string") return { stringValue: value };
  if (typeof value === "boolean") return { booleanValue: value };
  if (typeof value === "number") {
    if (!Number.isFinite(value)) throw new Error("Số không hợp lệ: " + value);
    if (Number.isInteger(value) && Math.abs(value) <= Number.MAX_SAFE_INTEGER) {
      return { integerValue: String(value) };
    }
    return { doubleValue: value };
  }
  if (Array.isArray(value)) {
    return { arrayValue: { values: value.map(toFirestoreValue) } };
  }
  if (typeof value === "object") {
    const fields = {};
    for (const [key, child] of Object.entries(value)) {
      if (child !== undefined) fields[key] = toFirestoreValue(child);
    }
    return { mapValue: { fields } };
  }
  throw new Error("Kiểu dữ liệu không hỗ trợ: " + typeof value);
}

function toFirestoreFields(object) {
  const fields = {};
  for (const [key, value] of Object.entries(object)) {
    if (value !== undefined) fields[key] = toFirestoreValue(value);
  }
  return fields;
}

function toMillis(date, time) {
  const value = Date.parse(`${date}T${time}:00${VN_OFFSET}`);
  if (!Number.isFinite(value)) {
    throw new Error(`Ngày/giờ không hợp lệ: ${date} ${time}`);
  }
  return value;
}

/** Ngày theo giờ Việt Nam, dạng yyyy-MM-dd. */
function vnDay(millis) {
  return new Date(millis + 7 * 60 * 60 * 1000).toISOString().slice(0, 10);
}

function buildActivities(festival, docId, warnings) {
  const activities = [];
  const source = Array.isArray(festival.activities) ? festival.activities : [];

  source.forEach((item, index) => {
    const label = `${festival.name} / mục ${index + 1}`;
    const name = String(item?.name || "").trim();
    const date = String(item?.date || "").trim();
    if (!name) {
      warnings.push(`${label}: thiếu name, bỏ qua.`);
      return;
    }
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      warnings.push(`${label}: date phải là yyyy-MM-dd, bỏ qua.`);
      return;
    }

    let startTime;
    let endTime;
    try {
      if (item.allDay) {
        startTime = toMillis(date, "00:00");
        endTime = toMillis(date, "23:59") + 59_000;
      } else {
        const start = String(item.start || "").trim();
        const end = String(item.end || "").trim();
        if (!start || !end) {
          warnings.push(`${label}: thiếu start/end (hoặc đặt allDay: true), bỏ qua.`);
          return;
        }
        startTime = toMillis(date, start);
        endTime = toMillis(date, end);
        if (endTime < startTime) endTime += 24 * 60 * 60 * 1000;
      }
    } catch (error) {
      warnings.push(`${label}: ${error.message}, bỏ qua.`);
      return;
    }

    if (festival.startDate && vnDay(startTime) < vnDay(festival.startDate)) {
      warnings.push(`${label}: bắt đầu trước ngày lễ hội.`);
    }
    if (festival.endDate && vnDay(startTime) > vnDay(festival.endDate)) {
      warnings.push(`${label}: bắt đầu sau ngày kết thúc lễ hội.`);
    }

    activities.push({
      id: `act_${docId}_${index + 1}`,
      name,
      description: String(item.description || "").trim(),
      venue: String(item.venue || "").trim(),
      startTime,
      endTime,
    });
  });

  return activities;
}

async function main() {
  if (!fs.existsSync(activitiesPath)) {
    throw new Error("Không tìm thấy file JSON: " + activitiesPath);
  }
  const raw = readJson(activitiesPath);
  const festivals = Array.isArray(raw) ? raw : raw.festivals;
  if (!Array.isArray(festivals)) {
    throw new Error("File JSON phải là mảng hoặc object có trường festivals[].");
  }

  let googleServices = null;
  if (fs.existsSync(googleServicesPath)) {
    try {
      googleServices = readJson(googleServicesPath);
    } catch {
      // Không bắt buộc.
    }
  }
  const googleProjectId = googleServices?.project_info?.project_id || null;

  const resolvedKeyPath = resolveKeyPath();
  if (!fs.existsSync(resolvedKeyPath)) {
    throw new Error(
      "Chưa có service account key nên không thể đọc/ghi Firestore.\n" +
      "  Lưu file key vào: " + resolvedKeyPath + "\n" +
      "  (file này đã nằm trong .gitignore)"
    );
  }
  const serviceAccount = readJson(resolvedKeyPath);
  if (!serviceAccount.client_email || !serviceAccount.private_key) {
    throw new Error("File key không phải service account hợp lệ: " + resolvedKeyPath);
  }
  const projectId = argValue("--project", serviceAccount.project_id || googleProjectId);
  if (!projectId) {
    throw new Error("Không xác định được project id. Dùng --project <id>.");
  }

  const baseUrl = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents`;
  const documentRoot = `projects/${projectId}/databases/(default)/documents`;
  const accessToken = await getAccessToken(serviceAccount);

  const existing = [];
  let pageToken = null;
  do {
    const params = new URLSearchParams({ pageSize: "1000" });
    if (pageToken) params.set("pageToken", pageToken);
    const response = await fetch(`${baseUrl}/${COLLECTION}?${params}`, {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    if (!response.ok) {
      throw new Error(`Đọc Firestore thất bại (${response.status}): ${await response.text()}`);
    }
    const data = await response.json();
    for (const doc of data.documents || []) {
      existing.push({
        docId: doc.name.split("/").pop(),
        name: doc.fields?.name?.stringValue || "",
        startDate: Number(doc.fields?.startDate?.integerValue || 0),
        endDate: Number(doc.fields?.endDate?.integerValue || 0),
      });
    }
    pageToken = data.nextPageToken || null;
  } while (pageToken);

  const byId = new Map();
  const byName = new Map();
  for (const entry of existing) {
    byId.set(entry.docId, entry);
    if (entry.name) byName.set(normalizeName(entry.name), entry);
  }

  const warnings = [];
  const plan = [];
  for (const item of festivals) {
    const label = item?.name || item?.id || "(không tên)";
    if (!item || typeof item !== "object") {
      warnings.push(`${label}: không phải object, bỏ qua.`);
      continue;
    }
    const target = (item.id && byId.get(String(item.id).trim()))
      || byName.get(normalizeName(item.name));
    if (!target) {
      warnings.push(`${label}: không tìm thấy lễ hội trên Firestore, bỏ qua.`);
      continue;
    }
    const activities = buildActivities(
      { ...item, startDate: target.startDate, endDate: target.endDate },
      target.docId,
      warnings
    );
    if (activities.length === 0) {
      warnings.push(`${label}: không có hoạt động hợp lệ, bỏ qua.`);
      continue;
    }
    plan.push({ docId: target.docId, name: target.name, activities });
  }

  console.log(`Project: ${projectId}`);
  console.log(`File: ${activitiesPath}`);
  console.log(`Kế hoạch: cập nhật ${plan.length} lễ hội, ${warnings.length} cảnh báo`);
  for (const step of plan) {
    console.log(`  [UPDATE] ${step.name} -> ${step.docId} (${step.activities.length} hoạt động)`);
    for (const activity of step.activities) {
      const start = new Date(activity.startTime).toISOString();
      const end = new Date(activity.endTime).toISOString();
      console.log(`      - ${activity.name}: ${start} → ${end}`);
    }
  }
  for (const warning of warnings) {
    console.log(`  [WARN] ${warning}`);
  }

  if (!apply) {
    console.log("\nDry-run: chưa ghi gì. Chạy lại với --apply để ghi thật.");
    return;
  }

  const writes = plan.map((step) => ({
    update: {
      name: `${documentRoot}/${COLLECTION}/${encodeURIComponent(step.docId)}`,
      fields: toFirestoreFields({
        activities: step.activities,
        updatedAt: Date.now(),
      }),
    },
    updateMask: { fieldPaths: ["activities", "updatedAt"] },
  }));

  const response = await fetch(`${baseUrl}:commit`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${accessToken}`,
    },
    body: JSON.stringify({ writes }),
  });
  if (!response.ok) {
    throw new Error(`Ghi Firestore thất bại (${response.status}): ${await response.text()}`);
  }
  console.log(`\nHoàn tất: đã cập nhật ${writes.length} lễ hội.`);
}

main().catch((error) => {
  console.error("\nLỖI:", error.message);
  process.exitCode = 1;
});
