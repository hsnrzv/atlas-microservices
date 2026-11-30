#!/usr/bin/env bash
# BE-4.6 load check (PLAN-BACKEND §12, Phase 4): p95 latency of GET /dashboard and GET /goals/{id}/tree with a goal
# of 500 nodes. Proposed target: p95 < 300 ms on the test stage; not a gate before Phase 9.
#
# Creates one goal (20 milestones x 4 checkpoints x 5 steps = 500 nodes; in every other milestone three of five
# steps per checkpoint are completed) for the calling owner, measures both reads and deletes the goal again
# (ATLAS_PERF_KEEP_GOAL=true keeps it). Requires bash, curl and jq.
#
#   Local (dev identity, no token): ./mvnw spring-boot:run -Dspring-boot.run.profiles=local, then
#     scripts/perf-check.sh
#   Test stage: ATLAS_BASE_URL=https://test.example ATLAS_TOKEN=<access token> scripts/perf-check.sh
#
# Environment: ATLAS_BASE_URL (default http://localhost:8080), ATLAS_TOKEN (bearer token; omit for the local
# identity), ATLAS_PERF_REQUESTS (measured requests per endpoint, default 200), ATLAS_PERF_CONCURRENCY (parallel
# clients, default 1), ATLAS_PERF_TARGET_MS (default 300). Exit code 1 if a p95 misses the target.
set -euo pipefail

BASE_URL="${ATLAS_BASE_URL:-http://localhost:8080}"
API="${BASE_URL%/}/api/v1"
REQUESTS="${ATLAS_PERF_REQUESTS:-200}"
CONCURRENCY="${ATLAS_PERF_CONCURRENCY:-1}"
TARGET_MS="${ATLAS_PERF_TARGET_MS:-300}"
WARMUP=20

AUTH=()
if [[ -n "${ATLAS_TOKEN:-}" ]]; then
  AUTH=(-H "Authorization: Bearer ${ATLAS_TOKEN}")
fi

work="$(mktemp -d)"
goal_id=""

etag_of() { # header file -> ETag value
  tr -d '\r' < "$1" | awk 'tolower($1) == "etag:" { print $2 }'
}

cleanup() {
  if [[ -n "$goal_id" && "${ATLAS_PERF_KEEP_GOAL:-false}" != "true" ]]; then
    curl -sS -o /dev/null -D "$work/goal-headers" ${AUTH[@]+"${AUTH[@]}"} "$API/goals/$goal_id" || true
    local etag
    etag="$(etag_of "$work/goal-headers")"
    if [[ -n "$etag" ]]; then
      curl -sS -o /dev/null -X DELETE ${AUTH[@]+"${AUTH[@]}"} -H "If-Match: $etag" "$API/goals/$goal_id" || true
      echo "Deleted goal $goal_id."
    fi
  fi
  rm -rf "$work"
}
trap cleanup EXIT

post() { # url json -> response body; the ETag is stored in $work/etag
  curl -sS --fail-with-body ${AUTH[@]+"${AUTH[@]}"} -H 'Content-Type: application/json' -D "$work/headers" \
    -X POST "$1" -d "$2"
  etag_of "$work/headers" > "$work/etag"
}

node() { # parentId|null nodeType title -> node id
  local parent="null"
  if [[ "$1" != "null" ]]; then parent="\"$1\""; fi
  post "$API/goals/$goal_id/nodes" "{\"parentId\":$parent,\"nodeType\":\"$2\",\"title\":\"$3\"}" | jq -r .id
}

echo "Seeding a 500-node goal at $API ..."
goal_id="$(post "$API/goals" '{"title":"Perf check (BE-4.6)","status":"ACTIVE"}' | jq -r .id)"
for m in $(seq 1 20); do
  milestone="$(node null MILESTONE "Milestone $m")"
  for c in $(seq 1 4); do
    checkpoint="$(node "$milestone" CHECKPOINT "Checkpoint $m.$c")"
    for t in $(seq 1 5); do
      task="$(node "$checkpoint" TASK "Step $m.$c.$t")"
      if (( m % 2 == 1 && t <= 3 )); then
        curl -sS --fail-with-body -o /dev/null ${AUTH[@]+"${AUTH[@]}"} -H "If-Match: $(cat "$work/etag")" \
          -X POST "$API/goals/$goal_id/nodes/$task/complete"
      fi
    done
  done
done
nodes="$(curl -sS --fail-with-body ${AUTH[@]+"${AUTH[@]}"} "$API/goals/$goal_id/tree" \
  | jq '[.. | objects | select(has("nodeType"))] | length')"
echo "Goal $goal_id has $nodes nodes."

measure() { # name url
  local file="$work/$1.times"
  for _ in $(seq 1 "$WARMUP"); do curl -sS -o /dev/null --fail ${AUTH[@]+"${AUTH[@]}"} "$2"; done
  seq 1 "$REQUESTS" | xargs -P "$CONCURRENCY" -I{} \
    curl -sS -o /dev/null --fail ${AUTH[@]+"${AUTH[@]}"} -w '%{time_total}\n' "$2" > "$file"
  sort -n "$file" | awk -v name="$1" -v target="$TARGET_MS" '
    { t[NR] = $1 * 1000 }
    function at(q,  i) { i = int(NR * q); if (i < NR * q) i++; return t[i] }
    END {
      p95 = at(0.95)
      printf "%-10s n=%d  p50=%.1f ms  p95=%.1f ms  max=%.1f ms  (target p95 < %d ms)\n",
        name, NR, at(0.50), p95, t[NR], target
      exit (p95 < target) ? 0 : 1
    }'
}

status=0
measure dashboard "$API/dashboard" || status=1
measure tree "$API/goals/$goal_id/tree" || status=1
exit "$status"
