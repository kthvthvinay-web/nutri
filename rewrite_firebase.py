import re

with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'r') as f:
    content = f.read()

# Add imports
imports = """
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await
import android.util.Log
"""
content = content.replace("import com.example.data.model.User", imports + "import com.example.data.model.User")

# Update register function
register_replacement = """
    suspend fun register(user: User): Boolean {
        try {
            Log.d("FirebaseAudit", "Registration Started for ${user.email}")
            
            // 1. Firebase Authentication
            val auth = FirebaseAuth.getInstance()
            val authResult = auth.createUserWithEmailAndPassword(user.email, user.passwordHash).await()
            val uid = authResult.user?.uid
            
            if (uid != null) {
                Log.d("FirebaseAudit", "Firebase Authentication Success. User UID Created: $uid")
                
                // 2. Realtime Database Write
                Log.d("FirebaseAudit", "Realtime Database Write Started")
                val db = FirebaseDatabase.getInstance().reference
                
                // Save to users
                val userRoleData = mapOf("uid" to uid, "role" to user.role)
                db.child("users").child(uid).setValue(userRoleData).await()
                
                // Save to specific role collection
                when (user.role) {
                    "PATIENT" -> {
                        db.child("patients").child(uid).setValue(user).await()
                    }
                    "DOCTOR" -> {
                        db.child("doctors").child(uid).setValue(user).await()
                    }
                    "HOSPITAL" -> {
                        db.child("hospitals").child(uid).setValue(user).await()
                    }
                    "ADMIN" -> {
                        db.child("admins").child(uid).setValue(user).await()
                    }
                }
                Log.d("FirebaseAudit", "Realtime Database Write Success. Profile Created.")
            }
        } catch (e: Exception) {
            Log.e("FirebaseAudit", "Registration Failed: ${e.message}", e)
            return false
        }
        
        // Also save locally to preserve all existing functionality cleanly
        val existing = userDao.getUserDirect(user.email)
        if (existing != null) return false
        userDao.insertUser(user)
        com.example.util.WebSocketSyncManager.transmitUserSync(user)
        return true
    }
"""

content = re.sub(r'suspend fun register\(user: User\): Boolean \{.*?\n    \}', register_replacement.strip(), content, flags=re.DOTALL)

login_replacement = """
    suspend fun login(email: String, passwordHash: String): User? {
        try {
            val auth = FirebaseAuth.getInstance()
            auth.signInWithEmailAndPassword(email, passwordHash).await()
            Log.d("FirebaseAudit", "Firebase Login Success")
        } catch (e: Exception) {
            Log.e("FirebaseAudit", "Firebase Login Failed: ${e.message}", e)
            // Even if Firebase fails, we still allow local fallback if they exist locally
        }
        
        val user = userDao.getUserDirect(email)
        return if (user != null && user.passwordHash == passwordHash) {
            user
        } else {
            null
        }
    }
"""

content = re.sub(r'suspend fun login\(email: String, passwordHash: String\): User\? \{.*?\n    \}', login_replacement.strip(), content, flags=re.DOTALL)

with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'w') as f:
    f.write(content)
