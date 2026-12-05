#!/usr/bin/env node
// Proxy local sans dépendances externes : app Android Compose -> proxy -> hub Agnes.
// La clé API est lue dans $HOME/.config/gnos/env (hors dépôt). Elle n'est jamais
// codée en dur, écrite dans un log ni envoyée au client.

import http from 'node:http';
import { Readable } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import { readFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';

const HOST = '127.0.0.1';
const PORT = Number.parseInt(process.env.PORT ?? '8080', 10);
const ENV_PATH = join(homedir(), '.config', 'gnos', 'env');
const DEFAULT_API_BASE = 'https://apihub.agnes-ai.com/v1';
const DEFAULT_MODEL = 'agnes-2.5-flash';
const MAX_BODY_BYTES = 10 * 1024 * 1024; // 10 MiO

// Charge un fichier KEY=VALUE (lignes vides et commentaires ignorés).
function loadEnv(path) {
  const values = {};
  let raw;
  try {
    raw = readFileSync(path, 'utf8');
  } catch {
    return values; // Configuration absente : /health reste honnête, /v1 renverra 502.
  }
  for (const line of raw.replace(/^\uFEFF/, '').split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith('#') || trimmed.startsWith(';')) continue;
    const entry = trimmed.startsWith('export ') ? trimmed.slice(7) : trimmed;
    const eq = entry.indexOf('=');
    if (eq < 1) continue;
    const key = entry.slice(0, eq).trim();
    let value = entry.slice(eq + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    values[key] = value;
  }
  return values;
}

const env = loadEnv(ENV_PATH);
const apiKey = env.AGNES_API_KEY ?? '';
const apiBase = (env.AGNES_API_BASE || DEFAULT_API_BASE).replace(/\/+$/, '');
const model = env.AGNES_MODEL || DEFAULT_MODEL;

function applyCors(res) {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
}

function sendJson(res, status, payload) {
  res.statusCode = status;
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.end(JSON.stringify(payload));
}

function sendError(res, status, message) {
  sendJson(res, status, { error: { message, type: 'proxy_error' } });
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > MAX_BODY_BYTES) {
        reject(Object.assign(new Error('payload too large'), { status: 413 }));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
    req.on('error', reject);
  });
}

const server = http.createServer(async (req, res) => {
  applyCors(res);
  const { pathname } = new URL(req.url ?? '/', `http://${HOST}`);

  // Préflight CORS.
  if (req.method === 'OPTIONS') {
    res.statusCode = 204;
    res.end();
    return;
  }

  // Santé : jamais la clé, seulement le modèle configuré.
  if (req.method === 'GET' && pathname === '/health') {
    sendJson(res, 200, { ok: true, model });
    return;
  }

  if (req.method === 'POST' && pathname === '/v1/chat/completions') {
    let controller;
    try {
      const raw = await readBody(req);
      let body;
      try {
        body = JSON.parse(raw);
      } catch {
        sendError(res, 400, 'invalid JSON body');
        return;
      }
      if (!body || typeof body !== 'object' || Array.isArray(body)) {
        sendError(res, 400, 'JSON body must be an object');
        return;
      }
      // Le streaming est le mode par défaut du proxy ; une valeur explicite est respectée.
      if (!('stream' in body)) body.stream = true;

      if (!apiKey) {
        sendError(res, 502, 'proxy misconfigured: missing API key');
        return;
      }

      controller = new AbortController();
      res.on('close', () => controller.abort());

      let upstream;
      try {
        upstream = await fetch(`${apiBase}/chat/completions`, {
          method: 'POST',
          headers: {
            Authorization: `Bearer ${apiKey}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify(body),
          signal: controller.signal,
        });
      } catch {
        // Erreur réseau : message générique, sans en-têtes ni clé.
        if (!res.headersSent) sendError(res, 502, 'upstream request failed');
        else res.end();
        return;
      }

      // Pipe : statut, content-type et corps (y compris les chunks SSE).
      res.statusCode = upstream.status;
      const contentType = upstream.headers.get('content-type');
      if (contentType) res.setHeader('Content-Type', contentType);
      res.setHeader('Cache-Control', 'no-cache, no-transform');
      res.flushHeaders?.();

      if (!upstream.body) {
        res.end();
        return;
      }
      try {
        await pipeline(Readable.fromWeb(upstream.body), res);
      } catch {
        // Déconnexion client ou fin anticipée du flux : rien de sensible à logger.
        res.end();
      }
      return;
    } catch (err) {
      if (!res.headersSent) {
        sendError(res, err?.status === 413 ? 413 : 502, err?.status === 413 ? 'payload too large' : 'proxy error');
      } else {
        res.end();
      }
      return;
    } finally {
      if (controller && res.writableEnded) controller.abort();
    }
  }

  sendError(res, 404, 'not found');
});

server.listen(PORT, HOST, () => {
  // Log sans secret : ni clé, ni en-têtes, ni corps de requête.
  console.log(`[gnos-proxy] listening on http://${HOST}:${PORT} (model: ${model})`);
});
