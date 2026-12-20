// Cloudflare Worker mirror for Qingwen AI's update manifest.
// Deploy with `wrangler deploy`, then put the printed URL + /update.json into
// the app: Settings -> Update & About -> 更新源设置.
const MANIFEST_URL = "https://hyj-hello.github.io/qingwen-ai/update.json";

function corsHeaders() {
  return {
    "access-control-allow-origin": "*",
    "access-control-allow-methods": "GET, HEAD, OPTIONS",
    "access-control-allow-headers": "accept, user-agent",
  };
}

function jsonHeaders(extra = {}) {
  return {
    "content-type": "application/json; charset=utf-8",
    ...corsHeaders(),
    ...extra,
  };
}

export default {
  async fetch(request) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: corsHeaders() });
    if (request.method !== "GET" && request.method !== "HEAD") {
      return new Response(JSON.stringify({ error: "method not allowed" }), {
        status: 405,
        headers: jsonHeaders(),
      });
    }
    if (url.pathname === "/") {
      return Response.redirect("https://hyj-hello.github.io/qingwen-ai/", 302);
    }
    if (url.pathname !== "/update.json") {
      return new Response(JSON.stringify({ error: "not found" }), {
        status: 404,
        headers: jsonHeaders(),
      });
    }

    let upstream;
    try {
      upstream = await fetch(MANIFEST_URL, {
        headers: { accept: "application/json", "user-agent": "QingwenAI-update-mirror" },
        cf: { cacheTtl: 300, cacheEverything: true },
      });
    } catch (error) {
      return new Response(JSON.stringify({ error: "upstream unavailable" }), {
        status: 502,
        headers: jsonHeaders(),
      });
    }
    if (!upstream.ok) {
      return new Response(JSON.stringify({ error: "upstream returned " + upstream.status }), {
        status: 502,
        headers: jsonHeaders(),
      });
    }

    // Only pass through a minimal, typed manifest so an upstream HTML error
    // page can never be mistaken for a valid update response.
    let data;
    try {
      data = await upstream.json();
    } catch (error) {
      return new Response(JSON.stringify({ error: "invalid upstream manifest" }), {
        status: 502,
        headers: jsonHeaders(),
      });
    }
    if (
      typeof data.versionName !== "string" ||
      typeof data.versionCode !== "number" ||
      typeof data.downloadUrl !== "string" ||
      !data.downloadUrl.startsWith("https://")
    ) {
      return new Response(JSON.stringify({ error: "invalid upstream manifest" }), {
        status: 502,
        headers: jsonHeaders(),
      });
    }
    return new Response(JSON.stringify(data), {
      status: 200,
      headers: jsonHeaders({ "cache-control": "public, max-age=300" }),
    });
  },
};
