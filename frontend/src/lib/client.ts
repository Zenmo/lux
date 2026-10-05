// The frontend's one engine client. `VITE_ENGINE_API` overrides the base URL; everything the app reads
// from the engine goes through this instance, so the shapes are compiled from backend/shared/.../dto.

import { DefaultLuxClient } from "lux-shared"

export const API_BASE = (
    import.meta.env?.VITE_ENGINE_API ?? "http://localhost:8080"
).replace(/\/$/, "")

/** Kotlin/JS API client shared with the JVM backend. */
export const client = new DefaultLuxClient(API_BASE)
