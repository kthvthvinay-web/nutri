import re

with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'r') as f:
    content = f.read()

if "fun updateOnlineStatus" not in content:
    new_dao = """    @Query("UPDATE users SET isOnline = :isOnline WHERE email = :email")
    suspend fun updateOnlineStatus(email: String, isOnline: Boolean)
"""
    content = content.replace("    @Query(\"UPDATE users SET approved = 1 WHERE email = :email\")", new_dao + "    @Query(\"UPDATE users SET approved = 1 WHERE email = :email\")")
    
    with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'w') as f:
        f.write(content)

with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'r') as f:
    content = f.read()

if "fun updateUserOnlineStatus" not in content:
    new_repo = """    suspend fun updateUserOnlineStatus(email: String, isOnline: Boolean) {
        userDao.updateOnlineStatus(email, isOnline)
    }
"""
    content = content.replace("    suspend fun clearAllRegisteredAccounts() {", new_repo + "    suspend fun clearAllRegisteredAccounts() {")
    
    with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'w') as f:
        f.write(content)
