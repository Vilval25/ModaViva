package pe.modaviva.app.di

import pe.modaviva.app.data.repository.FirebasePushTokenRepository
import pe.modaviva.app.domain.repository.PushTokenRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import pe.modaviva.app.data.network.MonitorDeConexion
import pe.modaviva.app.data.network.MonitorDeConexionAndroid
import pe.modaviva.app.data.repository.FirebaseAuthRepository
import pe.modaviva.app.data.repository.FirestoreAnalyticsRepository
import pe.modaviva.app.data.repository.FirebaseBackendRepository
import pe.modaviva.app.data.repository.FirestoreCatalogoRepository
import pe.modaviva.app.data.repository.FirebaseChatAssistantRepository
import pe.modaviva.app.data.repository.FirebaseFittingConfigRepository
import pe.modaviva.app.data.repository.FirebaseFittingRepository
import pe.modaviva.app.data.repository.FirebaseTryOnRepository
import pe.modaviva.app.domain.repository.ChatAssistantRepository
import pe.modaviva.app.domain.repository.FittingRepository
import pe.modaviva.app.domain.repository.TryOnRepository
import pe.modaviva.app.data.repository.FirestoreDireccionRepository
import pe.modaviva.app.data.repository.FirestoreNotificacionRepository
import pe.modaviva.app.domain.repository.NotificacionRepository
import pe.modaviva.app.data.repository.FirestoreOrderRepository
import pe.modaviva.app.data.repository.FirestoreSolicitudRepository
import pe.modaviva.app.domain.repository.OrderRepository
import pe.modaviva.app.domain.repository.SolicitudRepository
import pe.modaviva.app.data.repository.FirestoreFavoritosRepository
import pe.modaviva.app.data.repository.FirestorePortadaRepository
import pe.modaviva.app.data.repository.FirestoreStockRepository
import pe.modaviva.app.data.repository.FirestoreTiendaRepository
import pe.modaviva.app.data.repository.PersistentSessionRepository
import pe.modaviva.app.data.repository.RoomCartRepository
import pe.modaviva.app.domain.repository.AnalyticsRepository
import pe.modaviva.app.domain.repository.AuthRepository
import pe.modaviva.app.domain.repository.BackendRepository
import pe.modaviva.app.domain.repository.CartRepository
import pe.modaviva.app.domain.repository.CatalogoRepository
import pe.modaviva.app.domain.repository.DireccionRepository
import pe.modaviva.app.domain.repository.FavoritosRepository
import pe.modaviva.app.domain.repository.FittingConfigRepository
import pe.modaviva.app.domain.repository.PortadaRepository
import pe.modaviva.app.domain.repository.SessionRepository
import pe.modaviva.app.domain.repository.StockRepository
import pe.modaviva.app.domain.repository.TiendaRepository
import javax.inject.Singleton
import pe.modaviva.app.data.location.LocationService
import pe.modaviva.app.domain.repository.UbicacionRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindUbicacionRepository(
        impl: LocationService,
    ): UbicacionRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: FirebaseAuthRepository,
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindSessionRepository(
        impl: PersistentSessionRepository,
    ): SessionRepository

    @Binds
    @Singleton
    abstract fun bindBackendRepository(
        impl: FirebaseBackendRepository,
    ): BackendRepository

    @Binds
    @Singleton
    abstract fun bindCatalogoRepository(
        impl: FirestoreCatalogoRepository,
    ): CatalogoRepository

    @Binds
    @Singleton
    abstract fun bindMonitorDeConexion(
        impl: MonitorDeConexionAndroid,
    ): MonitorDeConexion

    @Binds
    @Singleton
    abstract fun bindStockRepository(
        impl: FirestoreStockRepository,
    ): StockRepository

    @Binds
    @Singleton
    abstract fun bindDireccionRepository(
        impl: FirestoreDireccionRepository,
    ): DireccionRepository

    @Binds
    @Singleton
    abstract fun bindCartRepository(
        impl: RoomCartRepository,
    ): CartRepository

    @Binds
    @Singleton
    abstract fun bindTiendaRepository(
        impl: FirestoreTiendaRepository,
    ): TiendaRepository

    @Binds
    @Singleton
    abstract fun bindPortadaRepository(impl: FirestorePortadaRepository): PortadaRepository

    @Binds
    @Singleton
    abstract fun bindFavoritosRepository(impl: FirestoreFavoritosRepository): FavoritosRepository

    @Binds
    @Singleton
    abstract fun bindFittingConfigRepository(
        impl: FirebaseFittingConfigRepository,
    ): FittingConfigRepository

    @Binds
    @Singleton
    abstract fun bindFittingRepository(
        impl: FirebaseFittingRepository,
    ): FittingRepository

    @Binds
    @Singleton
    abstract fun bindOrderRepository(
        impl: FirestoreOrderRepository,
    ): OrderRepository

    @Binds
    @Singleton
    abstract fun bindSolicitudRepository(
        impl: FirestoreSolicitudRepository,
    ): SolicitudRepository

    @Binds
    @Singleton
    abstract fun bindAnalyticsRepository(
        impl: FirestoreAnalyticsRepository,
    ): AnalyticsRepository

    @Binds
    @Singleton
    abstract fun bindTryOnRepository(
        impl: FirebaseTryOnRepository,
    ): TryOnRepository

    @Binds
    @Singleton
    abstract fun bindNotificacionRepository(
        impl: FirestoreNotificacionRepository,
    ): NotificacionRepository

    @Binds
    @Singleton
    abstract fun bindPushTokenRepository(
        impl: FirebasePushTokenRepository,
    ): PushTokenRepository

    @Binds
    @Singleton
    abstract fun bindChatAssistantRepository(
        impl: FirebaseChatAssistantRepository,
    ): ChatAssistantRepository
}
