# Page Visit Metrics Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Opening the dashboard records genuine daily PV/UV/IP without counting polling requests.

**Architecture:** HelloController records GET page visits through a PageVisitService. RedisUtil executes atomic daily counts and deduplication using existing connection settings and keys.

**Tech Stack:** Java 8, Spring MVC 5, javax.servlet 2.5, Jedis 3, existing Redis without upgrading it.

**Spec:** `docs/superpowers/specs/2026-12-11-page-visits-design.md`

## Global Constraints

- Preserve existing Redis authentication, SSH tunnels, upstream events and 10px map appearance.
- Use Shanghai business dates and a stable HttpOnly UUID browser cookie.
- Count only GET /hello, never HEAD or dashboard polling.
- Do not trust arbitrary forwarding headers or include secrets in tracked files.

## Review Focus

- Repeat visits reuse the browser cookie; new browser on the same IP increases UV but not IP.
- HEAD and metrics polling never count visits.
- Redis failure does not stop page rendering.
- Concurrent requests deduplicate UV and IP atomically.
- Day rollover counts the same visitor/IP once in the new day, without clearing historical values.

## Task 1: Count and display genuine page visits

**Files:** Modify HelloController, RedisUtil and README; create PageVisitService and focused controller/service/integration tests.

- [x] Write failing request/Cookie and service date tests; verify missing behavior.
- [x] Add atomic Redis page-view command, request collection and controller integration.
- [x] Run Java and frontend regression tests; build WAR.
- [x] Verify actual Redis concurrency using unique test fields and clean only those fields.
- [x] Verify deployed GET /hello increases today's PV, repeated cookie keeps UV stable, and polling does not change counts.
- [x] Document metric scope, startup and limitations; report actual verification outcomes.

## Verification

- Initial focused build failed because PageVisitService did not exist; implemented the missing behavior and verified the five service tests plus controller Redis-failure fallback passed.
- Full Maven package passed: 24 ordinary Java tests passed, one opt-in Redis integration test skipped by default. Six frontend test scripts passed.
- Separately ran the opt-in Redis integration test successfully: 40 concurrent requests from one browser/IP yielded PV=40, UV=1, IP=1; a second browser and then a second IP changed only the appropriate counters. Separate day fields counted independently. Random test fields and sets were removed.
- Deployed HTTP verification on 2026-12-11: first GET produced PV/UV/IP=1/1/1; same-cookie refresh produced 2/1/1; another cookie on the same IP produced 3/2/1. HEAD and two POST dashboard polls left counts unchanged; API visitor values matched Redis.
- Fresh read-only review found no material defects. No dependency upgrades or changes to the existing upstream Flink writer were made.
- This verification records three real HTTP test page visits in today's counters. HTTP evidence is in ignored `target/page-visits-20261211/verification.json`; no browser screenshot was collected.

## Implementation rulings

- Continue in the user's existing clean working directory so its configured Tomcat can deploy the WAR directly. No shared-branch push is part of this feature request.
- The preceding conversation already set the requested page-counting behavior; reuse it without another approval round.
