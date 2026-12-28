package com.example.a216806_rimaniza_project2.cloud

// PROJECT 2: FIREBASE AUTHENTICATION (login & register guna email + password)
// Sebelum ni password disimpan dalam Room (dalam phone). Sekarang Firebase Auth yang
// simpan & semak password kat server Google. Lebih selamat: password tak disimpan dalam app.
//
//   Firebase Auth = siapa user ni? betul ke password dia?
//   Room (users)  = profile user: nama, baby, due date, emergency contact, isAdmin

import com.example.a216806_rimaniza_project2.data.awaitResult
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

interface AuthRepository {
    val isAvailable: Boolean
    // Email user yang tengah login dalam Firebase (null = takde).
    val currentEmail: String?

    // null = berjaya, kalau tak return mesej error untuk screen.
    suspend fun signIn(email: String, password: String): String?
    suspend fun register(email: String, password: String): String?
    fun signOut()
}

class FirebaseAuthRepository(
    private val auth: FirebaseAuth?   // null = Firebase belum setup
) : AuthRepository {

    override val isAvailable: Boolean get() = auth != null

    override val currentEmail: String?
        get() = auth?.currentUser?.email?.lowercase()

    // ---------- LOGIN ----------
    override suspend fun signIn(email: String, password: String): String? {
        val firebase = auth ?: return "Firebase is not set up yet."
        return try {
            firebase.signInWithEmailAndPassword(email, password).awaitResult()
            null
        } catch (e: Exception) {
            friendlyError(e)
        }
    }

    // ---------- REGISTER ----------
    // Firebase cipta akaun baru dan terus login akaun tu.
    override suspend fun register(email: String, password: String): String? {
        val firebase = auth ?: return "Firebase is not set up yet."
        return try {
            firebase.createUserWithEmailAndPassword(email, password).awaitResult()
            null
        } catch (e: Exception) {
            friendlyError(e)
        }
    }

    // ---------- LOGOUT ----------
    override fun signOut() {
        auth?.signOut()
    }

    // Tukar error Firebase jadi ayat yang user faham.
    private fun friendlyError(e: Exception): String = when (e) {
        is FirebaseAuthUserCollisionException -> "This email is already registered."
        is FirebaseAuthWeakPasswordException -> "Password is too weak."
        is FirebaseAuthInvalidUserException -> "No account found with this email."
        is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password."
        is FirebaseNetworkException -> "No internet connection. Please try again."
        is FirebaseTooManyRequestsException -> "Too many attempts. Please wait and try again."
        else -> e.message ?: "Something went wrong. Please try again."
    }
}
