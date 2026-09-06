import re

with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'r') as f:
    content = f.read()

new_call_dao = """    @Query("SELECT * FROM call_sessions")
    fun getAllCalls(): Flow<List<CallSession>>
"""
content = content.replace("    @Query(\"SELECT * FROM call_sessions WHERE doctorEmail = :email OR patientEmail = :email ORDER BY timestamp DESC\")", new_call_dao + "\n    @Query(\"SELECT * FROM call_sessions WHERE doctorEmail = :email OR patientEmail = :email ORDER BY timestamp DESC\")")

new_activity_dao = """    @Query("SELECT * FROM activity_sessions")
    fun getAllActivitySessions(): Flow<List<ActivitySession>>
"""
content = content.replace("    @Query(\"SELECT * FROM activity_sessions WHERE patientEmail = :email ORDER BY date DESC\")", new_activity_dao + "\n    @Query(\"SELECT * FROM activity_sessions WHERE patientEmail = :email ORDER BY date DESC\")")

with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'w') as f:
    f.write(content)

with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'r') as f:
    content = f.read()

new_repo_methods = """    fun getAllCalls(): Flow<List<CallSession>> = callDao.getAllCalls()
    fun getAllActivitySessions(): Flow<List<com.example.data.model.ActivitySession>> = activitySessionDao.getAllActivitySessions()
"""
content = content.replace("    fun getCallSessions(email: String): Flow<List<CallSession>> = callDao.getCallSessionsForUser(email)", new_repo_methods + "\n    fun getCallSessions(email: String): Flow<List<CallSession>> = callDao.getCallSessionsForUser(email)")

with open('app/src/main/java/com/example/data/repository/AppRepository.kt', 'w') as f:
    f.write(content)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

new_viewmodel = """    val allFoodLogs: StateFlow<List<FoodLog>> = repository.getAllLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCalls: StateFlow<List<CallSession>> = repository.getAllCalls()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allActivitySessions: StateFlow<List<com.example.data.model.ActivitySession>> = repository.getAllActivitySessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
"""
if "val allFoodLogs" not in content:
    content = content.replace("    val allPatients: StateFlow<List<User>> = repository.getAllPatients()\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())", "    val allPatients: StateFlow<List<User>> = repository.getAllPatients()\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n" + new_viewmodel)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
