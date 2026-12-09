import { getApps, initializeApp } from "firebase-admin/app";
import { getFirestore, Firestore } from "firebase-admin/firestore";

// Admin SDK on the project's service account: no keys in the repo or the APK.
export function db(): Firestore {
  if (getApps().length === 0) initializeApp();
  return getFirestore();
}
