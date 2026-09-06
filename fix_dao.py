import re

with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'r') as f:
    content = f.read()

new_dao_methods = """    @Query("SELECT * FROM users WHERE role = 'DOCTOR'")
    fun getAllDoctors(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE role = 'HOSPITAL'")
    fun getAllHospitals(): Flow<List<User>>

    @Query("UPDATE users SET isOnline = :isOnline WHERE email = :email")
    suspend fun updateOnlineStatus(email: String, isOnline: Boolean)
"""

content = content.replace("    @Query(\"SELECT * FROM users WHERE role = 'DOCTOR'\")\n    fun getAllDoctors(): Flow<List<User>>", new_dao_methods)

with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'w') as f:
    f.write(content)
