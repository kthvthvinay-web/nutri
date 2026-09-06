import re

with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'r') as f:
    content = f.read()

new_dao = """    @Query("SELECT * FROM users WHERE role = 'DOCTOR'")
    fun getAllDoctors(): kotlinx.coroutines.flow.Flow<List<User>>

    @Query("SELECT * FROM users WHERE role = 'HOSPITAL'")
    fun getAllHospitals(): kotlinx.coroutines.flow.Flow<List<User>>
"""
content = re.sub(r'    @Query\("SELECT \* FROM users WHERE role = \'DOCTOR\'"\)\s*fun getAllDoctors\(\): kotlinx\.coroutines\.flow\.Flow<List<User>>', new_dao, content)

with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'w') as f:
    f.write(content)

with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'r') as f:
    content = f.read()

new_repo = """    fun getAllDoctors(): Flow<List<User>> = userDao.getAllDoctors()
    fun getAllHospitals(): Flow<List<User>> = userDao.getAllHospitals()
"""
content = re.sub(r'    fun getAllDoctors\(\): Flow<List<User>> = userDao\.getAllDoctors\(\)', new_repo, content)

with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'w') as f:
    f.write(content)
