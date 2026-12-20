package com.example.inspectrack.di

import android.content.Context
import com.example.inspectrack.BuildConfig
import com.example.inspectrack.data.auth.PerfilGuardado
import com.example.inspectrack.data.demo.CargadorDatosDemo
import com.example.inspectrack.data.fotos.AlmacenLocalFotos
import com.example.inspectrack.data.fotos.SubidorFotos
import com.example.inspectrack.data.fotos.SubirFotosWorker
import com.example.inspectrack.data.geo.AndroidGeocodificador
import com.example.inspectrack.data.repository.AndroidConectividadRepository
import com.example.inspectrack.data.repository.FakeAuthRepository
import com.example.inspectrack.data.repository.FakeConectividadRepository
import com.example.inspectrack.data.repository.FakeResultadoRepository
import com.example.inspectrack.data.repository.FakeTrabajoRepository
import com.example.inspectrack.data.repository.FirebaseAuthRepository
import com.example.inspectrack.data.repository.FirestoreResultadoRepository
import com.example.inspectrack.data.repository.FirestoreTrabajoRepository
import com.example.inspectrack.data.segen.DocxSegenReader
import com.example.inspectrack.data.segen.FakeSegenReader
import com.example.inspectrack.domain.geo.Geocodificador
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.repository.FotoRepository
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.example.inspectrack.domain.segen.SegenReader
import com.example.inspectrack.domain.usecase.AnularTrabajoUseCase
import com.example.inspectrack.domain.usecase.ArmarRutaUseCase
import com.example.inspectrack.domain.usecase.AsignarTrabajoUseCase
import com.example.inspectrack.domain.usecase.CambiarDibujanteUseCase
import com.example.inspectrack.domain.usecase.CambiarImportanciaUseCase
import com.example.inspectrack.domain.usecase.CancelarDerivacionUseCase
import com.example.inspectrack.domain.usecase.ContarInspeccionesSinEnviarUseCase
import com.example.inspectrack.domain.usecase.DerivarADibujoUseCase
import com.example.inspectrack.domain.usecase.EntregarDibujoUseCase
import com.example.inspectrack.domain.usecase.ImportarSegenUseCase
import com.example.inspectrack.domain.usecase.MarcarClienteAusenteUseCase
import com.example.inspectrack.domain.usecase.ObtenerRealizadosUseCase
import com.example.inspectrack.domain.usecase.ObtenerTrabajosCompletadosUseCase
import com.example.inspectrack.domain.usecase.ObtenerTrabajosDibujanteUseCase
import com.example.inspectrack.domain.usecase.ObtenerTrabajosPriorizadosUseCase
import com.example.inspectrack.domain.usecase.ReasignarTrabajoUseCase
import com.example.inspectrack.domain.usecase.RegistrarResultadoUseCase
import com.example.inspectrack.domain.usecase.VerHistorialUseCase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.storage.FirebaseStorage

class AppContainer(
    context: Context,
    private val useRealRepositories: Boolean = false
) {

    private val appContext: Context = context.applicationContext

    /**
     * Única instancia de Firestore de la app. La configuración se aplica acá, antes de cualquier uso
     * (Firestore no permite cambiarla después de la primera lectura o escritura).
     *
     * Caché persistente en disco: sin conexión se lee lo ya sincronizado y las escrituras quedan
     * encoladas hasta que vuelva Internet.
     */
    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(TAMANIO_CACHE_BYTES)
                        .build()
                )
                .build()
        }
    }

    val trabajoRepository: TrabajoRepository by lazy {
        if (useRealRepositories) {
            FirestoreTrabajoRepository(firestore, authRepository)
        } else {
            FakeTrabajoRepository()
        }
    }

    val resultadoRepository: ResultadoRepository by lazy {
        if (useRealRepositories) {
            FirestoreResultadoRepository(firestore, trabajoRepository) { trabajoId, nombres ->
                SubirFotosWorker.programar(appContext, trabajoId, nombres)
            }
        } else {
            FakeResultadoRepository(trabajoRepository)
        }
    }

    /** Las fotos se guardan siempre en el almacenamiento interno, con Firebase o con los Fake. */
    private val almacenLocalFotos: AlmacenLocalFotos by lazy { AlmacenLocalFotos(appContext) }

    val fotoRepository: FotoRepository get() = almacenLocalFotos

    /** Lo usa SubirFotosWorker. null con los repositorios Fake: no hay Storage donde subir. */
    val subidorFotos: SubidorFotos? by lazy {
        if (useRealRepositories) {
            SubidorFotos(firestore, FirebaseStorage.getInstance(), FirebaseAuth.getInstance(), almacenLocalFotos)
        } else {
            null
        }
    }

    val authRepository: AuthRepository by lazy {
        if (useRealRepositories) {
            FirebaseAuthRepository(FirebaseAuth.getInstance(), firestore, PerfilGuardado(appContext))
        } else {
            FakeAuthRepository()
        }
    }

    val conectividadRepository: ConectividadRepository by lazy {
        if (useRealRepositories) {
            AndroidConectividadRepository(appContext)
        } else {
            FakeConectividadRepository()
        }
    }

    val segenReader: SegenReader by lazy {
        DocxSegenReader()
    }

    /** Dirección → coordenadas con el Geocoder del sistema (necesita Internet). */
    val geocodificador: Geocodificador by lazy {
        AndroidGeocodificador(appContext)
    }

    /** Botón "Cargar datos de demo" del Panel: existe solo en builds debug y con Firebase. */
    val cargadorDatosDemo: CargadorDatosDemo? by lazy {
        if (useRealRepositories && BuildConfig.DEBUG) CargadorDatosDemo(firestore, geocodificador) else null
    }

    // Casos de Uso
    val obtenerTrabajosPriorizadosUseCase: ObtenerTrabajosPriorizadosUseCase by lazy {
        ObtenerTrabajosPriorizadosUseCase(trabajoRepository)
    }

    val obtenerTrabajosCompletadosUseCase: ObtenerTrabajosCompletadosUseCase by lazy {
        ObtenerTrabajosCompletadosUseCase(trabajoRepository, resultadoRepository)
    }

    val contarInspeccionesSinEnviarUseCase: ContarInspeccionesSinEnviarUseCase by lazy {
        ContarInspeccionesSinEnviarUseCase(authRepository, resultadoRepository, trabajoRepository)
    }

    val verHistorialUseCase: VerHistorialUseCase by lazy {
        VerHistorialUseCase(trabajoRepository, resultadoRepository)
    }

    val registrarResultadoUseCase: RegistrarResultadoUseCase by lazy {
        RegistrarResultadoUseCase(resultadoRepository, trabajoRepository)
    }

    val importarSegenUseCase: ImportarSegenUseCase by lazy {
        ImportarSegenUseCase(segenReader, geocodificador)
    }

    val asignarTrabajoUseCase: AsignarTrabajoUseCase by lazy {
        AsignarTrabajoUseCase(trabajoRepository)
    }

    val reasignarTrabajoUseCase: ReasignarTrabajoUseCase by lazy {
        ReasignarTrabajoUseCase(trabajoRepository, asignarTrabajoUseCase)
    }

    val anularTrabajoUseCase: AnularTrabajoUseCase by lazy {
        AnularTrabajoUseCase(trabajoRepository)
    }

    val derivarADibujoUseCase: DerivarADibujoUseCase by lazy {
        DerivarADibujoUseCase(trabajoRepository, resultadoRepository)
    }

    val cambiarDibujanteUseCase: CambiarDibujanteUseCase by lazy {
        CambiarDibujanteUseCase(trabajoRepository)
    }

    val cancelarDerivacionUseCase: CancelarDerivacionUseCase by lazy {
        CancelarDerivacionUseCase(trabajoRepository)
    }

    val entregarDibujoUseCase: EntregarDibujoUseCase by lazy {
        EntregarDibujoUseCase(trabajoRepository)
    }

    val obtenerTrabajosDibujanteUseCase: ObtenerTrabajosDibujanteUseCase by lazy {
        ObtenerTrabajosDibujanteUseCase(trabajoRepository)
    }

    val armarRutaUseCase: ArmarRutaUseCase by lazy {
        ArmarRutaUseCase(trabajoRepository)
    }

    val marcarClienteAusenteUseCase: MarcarClienteAusenteUseCase by lazy {
        MarcarClienteAusenteUseCase(trabajoRepository)
    }

    val cambiarImportanciaUseCase: CambiarImportanciaUseCase by lazy {
        CambiarImportanciaUseCase(trabajoRepository)
    }

    val obtenerRealizadosUseCase: ObtenerRealizadosUseCase by lazy {
        ObtenerRealizadosUseCase(trabajoRepository, resultadoRepository)
    }

    private companion object {
        const val TAMANIO_CACHE_BYTES = 100L * 1024 * 1024 // 100 MB
    }
}
