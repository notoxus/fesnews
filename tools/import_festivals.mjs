#!/usr/bin/env node
/**
 * Import festivals_vietnam.json vào Firestore.
 *
 * Mặc định chỉ chạy thử (dry-run), không ghi gì. Thêm --apply để ghi thật.
 *
 * Cách dùng:
 *   node tools/import_festivals.mjs --dry-run
 *   node tools/import_festivals.mjs --apply
 *
 * Cần service account key:
 *   Firebase Console → Project settings → Service accounts
 *   → Generate new private key → lưu thành tools/serviceAccountKey.json
 *
 * Script sẽ:
 *   - Khớp theo id trước, nếu không có thì khớp theo tên (bỏ dấu).
 *   - Cập nhật đúng document cũ, không tạo trùng.
 *   - Chỉ ghi các trường có trong JSON, giữ nguyên trường khác.
 */

import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const COLLECTION = "festivals";
const VALID_CATEGORIES = new Set([
  "TRADITIONAL", "SPIRITUAL", "HISTORICAL",
  "TOURISM", "FOOD", "MUSIC", "EXHIBITION",
]);

const args = process.argv.slice(2);
const apply = args.includes("--apply");

function argValue(name, fallback) {
  const index = args.indexOf(name);
  return index !== -1 && args[index + 1] ? args[index + 1] : fallback;
}

const festivalsPath = path.resolve(argValue("--file", path.join(ROOT, "festivals_vietnam.json")));
const keyPath = path.resolve(
  argValue("--key", process.env.GOOGLE_APPLICATION_CREDENTIALS
    || path.join(ROOT, "tools", "serviceAccountKey.json"))
);
const googleServicesPath = path.join(ROOT, "app", "google-services.json");

function readJson(filePath) {
  return JSON.parse(fs.readFileSync(filePath, "utf8"));
}

// Nếu người dùng quên đổi tên file key, tự tìm file service account trong tools/.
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

function sanitizeDocId(value) {
  if (value === null || value === undefined) return "";
  const id = String(value).trim().replace(/\//g, "_");
  if (!id || id === "." || id === ".." || id.length > 1500) return "";
  return id;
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

async function main() {
  if (!fs.existsSync(festivalsPath)) {
    throw new Error("Không tìm thấy file JSON: " + festivalsPath);
  }

  const raw = readJson(festivalsPath);
  const items = Array.isArray(raw) ? raw : raw.festivals;
  if (!Array.isArray(items)) {
    throw new Error("File JSON phải là mảng hoặc object có trường festivals[].");
  }

  let googleServices = null;
  if (fs.existsSync(googleServicesPath)) {
    try {
      googleServices = readJson(googleServicesPath);
    } catch {
      // Không bắt buộc, chỉ dùng để đọc project id/api key.
    }
  }
  const googleProjectId = googleServices?.project_info?.project_id || null;
  const apiKey = googleServices?.client?.[0]?.api_key?.[0]?.current_key || null;

  let serviceAccount = null;
  const resolvedKeyPath = resolveKeyPath();
  if (fs.existsSync(resolvedKeyPath)) {
    serviceAccount = readJson(resolvedKeyPath);
    if (!serviceAccount.client_email || !serviceAccount.private_key) {
      throw new Error("File key không phải service account hợp lệ: " + resolvedKeyPath);
    }
  }

  if (serviceAccount?.project_id && googleProjectId
      && serviceAccount.project_id !== googleProjectId
      && !args.includes("--project")) {
    throw new Error(
      `Key thuộc project "${serviceAccount.project_id}" nhưng app dùng "${googleProjectId}". ` +
      "Nếu đúng project thì thêm --project " + serviceAccount.project_id
    );
  }

  const projectId = argValue("--project", serviceAccount?.project_id || googleProjectId);
  if (!projectId) {
    throw new Error("Không xác định được project id. Dùng --project <id>.");
  }

  const baseUrl = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents`;
  const documentRoot = `projects/${projectId}/databases/(default)/documents`;
  let accessToken = null;
  if (serviceAccount) {
    accessToken = await getAccessToken(serviceAccount);
  } else if (apply) {
    throw new Error(
      "Chưa có service account key nên không thể ghi Firestore.\n" +
      "  Firebase Console → Project settings → Service accounts → Generate new private key\n" +
      "  Lưu file thành: " + resolvedKeyPath + "\n" +
      "  (file này đã nằm trong .gitignore)"
    );
  }

  // Đọc toàn bộ lễ hội hiện có (public read bằng API key, hoặc bằng quyền admin nếu có key).
  const existing = [];
  let pageToken = null;
  do {
    const params = new URLSearchParams({ pageSize: "1000" });
    if (pageToken) params.set("pageToken", pageToken);
    if (!accessToken && apiKey) params.set("key", apiKey);
    const response = await fetch(`${baseUrl}/${COLLECTION}?${params}`, {
      headers: accessToken ? { Authorization: `Bearer ${accessToken}` } : {},
    });
    if (!response.ok) {
      throw new Error(`Đọc Firestore thất bại (${response.status}): ${await response.text()}`);
    }
    const data = await response.json();
    for (const doc of data.documents || []) {
      existing.push({
        docId: doc.name.split("/").pop(),
        name: doc.fields?.name?.stringValue || "",
        id: doc.fields?.id?.stringValue || "",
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

  const plan = [];
  const warnings = [];
  for (let i = 0; i < items.length; i++) {
    const item = items[i];
    const label = `mục ${i + 1} (${item?.name || "không tên"})`;

    if (!item || typeof item !== "object" || Array.isArray(item)) {
      warnings.push(`${label}: không phải object, bỏ qua.`);
      continue;
    }
    const name = String(item.name || "").trim();
    if (!name) {
      warnings.push(`${label}: thiếu name, bỏ qua.`);
      continue;
    }
    const startDate = Number(item.startDate);
    const endDate = Number(item.endDate);
    if (!Number.isFinite(startDate) || !Number.isFinite(endDate)
        || startDate <= 0 || endDate <= 0 || startDate > endDate) {
      warnings.push(`${label}: startDate/endDate không hợp lệ, bỏ qua.`);
      continue;
    }

    let category = String(item.cat || "").trim();
    if (!VALID_CATEGORIES.has(category)) {
      warnings.push(`${label}: cat "${category}" không hợp lệ, dùng TRADITIONAL.`);
      category = "TRADITIONAL";
    }

    const wantedId = sanitizeDocId(item.id);
    let target = wantedId ? byId.get(wantedId) : null;
    let matchedBy = target ? "id" : null;
    if (!target) {
      target = byName.get(normalizeName(name));
      if (target) matchedBy = "name";
    }

    const docId = target ? target.docId : (wantedId || crypto.randomUUID());
    const fields = {
      ...item,
      id: docId,
      name,
      cat: category,
      startDate,
      endDate,
      updatedAt: Date.now(),
    };

    plan.push({
      action: target ? "update" : "create",
      docId,
      name,
      matchedBy,
      fields,
    });

    // Ghi lại vào index để 2 mục trùng tên/id trong cùng file không tạo 2 document.
    const entry = { docId, name, id: docId };
    byId.set(docId, entry);
    byName.set(normalizeName(name), entry);
  }

  const creates = plan.filter((p) => p.action === "create").length;
  const updates = plan.filter((p) => p.action === "update").length;
  console.log(`Project: ${projectId}`);
  console.log(`File: ${festivalsPath}`);
  console.log(`Hiện có trên Firestore: ${existing.length} lễ hội`);
  console.log(`Kế hoạch: ${creates} tạo mới, ${updates} cập nhật, ${warnings.length} bỏ qua`);
  for (const step of plan) {
    const tag = step.action === "create" ? "CREATE" : "UPDATE";
    const why = step.matchedBy === "name" ? " (khớp tên)" : "";
    console.log(`  [${tag}]${why} ${step.name} -> ${step.docId}`);
  }
  for (const warning of warnings) {
    console.log(`  [SKIP] ${warning}`);
  }

  if (!apply) {
    console.log("\nDry-run: chưa ghi gì. Chạy lại với --apply để ghi thật.");
    return;
  }

  const writes = plan.map((step) => ({
    update: {
      name: `${documentRoot}/${COLLECTION}/${encodeURIComponent(step.docId)}`,
      fields: toFirestoreFields(step.fields),
    },
    updateMask: { fieldPaths: Object.keys(step.fields) },
  }));

  const batchSize = 400;
  let written = 0;
  for (let start = 0; start < writes.length; start += batchSize) {
    const batch = writes.slice(start, start + batchSize);
    const response = await fetch(`${baseUrl}:commit`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${accessToken}`,
      },
      body: JSON.stringify({ writes: batch }),
    });
    if (!response.ok) {
      throw new Error(`Ghi Firestore thất bại (${response.status}): ${await response.text()}`);
    }
    written += batch.length;
    console.log(`Đã ghi ${written}/${writes.length} lễ hội...`);
  }
  console.log(`\nHoàn tất: ${creates} tạo mới, ${updates} cập nhật.`);
}

main().catch((error) => {
  console.error("\nLỖI:", error.message);
  process.exitCode = 1;
});
