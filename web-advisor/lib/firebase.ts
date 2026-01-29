import { initializeApp, getApps, getApp } from "firebase/app";
import { getAuth } from "firebase/auth";
import { getFirestore } from "firebase/firestore";
import { getStorage } from "firebase/storage";

const firebaseConfig = {
  apiKey: "AIzaSyAzY_tFk32M0ObO-lZZlrE4idkgL52VtWM",
  authDomain: "new-e70d7.firebaseapp.com",
  projectId: "new-e70d7",
  storageBucket: "new-e70d7.firebasestorage.app",
  messagingSenderId: "47406421196",
  appId: "1:47406421196:web:placeholder" 
};

// Initialize Firebase
const app = !getApps().length ? initializeApp(firebaseConfig) : getApp();
const auth = getAuth(app);
const db = getFirestore(app);
const storage = getStorage(app);

export { app, auth, db, storage };
