package org.agh.falsefriendapp.viewmodel

import org.agh.falsefriendapp.data.repository.ExerciseRepository
import org.agh.falsefriendapp.data.repository.FriendRepository
import org.agh.falsefriendapp.data.repository.StatsRepository
import org.agh.falsefriendapp.data.repository.UserRepository
import org.agh.falsefriendapp.fakes.FakeFriendApi
import org.agh.falsefriendapp.fakes.FakeUserApi

class SessionRepositories(
    friendApi: FakeFriendApi = FakeFriendApi(requests = listOf(2, 3)),
    exerciseApi: FakeExerciseApi = FakeExerciseApi(
        reviewIds = mapOf("translation" to listOf(1, 2), "connect" to listOf(5))
    )
) {
    val userApi = FakeUserApi()
    val user = UserRepository(userApi)
    val friends = FriendRepository(friendApi, userApi)
    val stats = StatsRepository(userApi, exerciseApi)
    val exercises = ExerciseRepository(exerciseApi, stats)
}
