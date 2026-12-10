package com.patitahub.app.feature.businessdetail

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.media.MediaRepository
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.UploadedMedia
import com.patitahub.app.core.model.Product
import com.patitahub.app.core.model.PublicBusiness
import com.patitahub.app.testing.FakeBusinessRepository
import com.patitahub.app.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BusinessDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repo = FakeBusinessRepository()
    private val media = object : MediaRepository {
        override suspend fun upload(kind: MediaKind, bytes: ByteArray): MediaResult<UploadedMedia> =
            error("no se usa")
        override suspend fun delete(key: String): MediaResult<Unit> = error("no se usa")
        override fun urlFor(key: String) = "https://fotos.test/$key"
    }

    private fun viewModel() = BusinessDetailViewModel(repo, media)

    private fun pub(isPro: Boolean) = PublicBusiness(
        id = "b1", name = "Vet Central", typeDb = "veterinaria", lat = -17.78, lng = -63.18, isPro = isPro,
        contactPhone = if (isPro) "+59171234567" else null,
    )

    @Test
    fun `ficha con Pro trae productos`() {
        repo.publicBusinesses["b1"] = pub(true)
        repo.publicProductsById["b1"] = listOf(Product("p1", "Alimento", priceBs = 85.5))
        val vm = viewModel()
        vm.load("b1")
        val state = vm.state.value as BusinessDetailState.Content
        assertEquals(1, state.products.size)
        assertTrue("publicProducts" in repo.calls)
    }

    @Test
    fun `ficha sin Pro no pide productos`() {
        repo.publicBusinesses["b1"] = pub(false)
        val vm = viewModel()
        vm.load("b1")
        val state = vm.state.value as BusinessDetailState.Content
        assertTrue(state.products.isEmpty())
        assertTrue("publicProducts" !in repo.calls)
    }

    @Test
    fun `negocio inexistente queda no disponible`() {
        val vm = viewModel()
        vm.load("nope")
        assertEquals(BusinessDetailState.Unavailable, vm.state.value)
    }

    @Test
    fun `error de red y reintento`() {
        repo.publicBusinesses["b1"] = pub(false)
        repo.failWith = DataError.NETWORK
        val vm = viewModel()
        vm.load("b1")
        assertEquals(BusinessDetailState.Failed(DataError.NETWORK), vm.state.value)
        vm.retry()
        assertTrue(vm.state.value is BusinessDetailState.Content)
    }

    @Test
    fun `url de foto sale del repositorio de media`() {
        assertEquals("https://fotos.test/logo/x.jpg", viewModel().photoUrl("logo/x.jpg"))
    }

    @Test
    fun `precio en formato boliviano`() {
        assertEquals("Bs 85,50", formatBs(85.5))
        assertEquals("Bs 1.234,00", formatBs(1234.0))
        assertEquals("Bs 0,99", formatBs(0.99))
    }

    @Test
    fun `enlaces de contacto`() {
        assertEquals("tel:+59171234567", dialUri("71234567"))
        assertEquals("https://wa.me/59171234567", whatsappUrl("+591 7123 4567"))
        assertNull(dialUri("123"))
        assertNull(whatsappUrl(null))
    }

    @Test
    fun `uri geo codifica el nombre`() {
        assertEquals(
            "geo:-17.784000,-63.182000?q=-17.784000,-63.182000(Vet%20Central%20%26%20Co)",
            geoUri(-17.784, -63.182, "Vet Central & Co"),
        )
    }

    @Test
    fun `url web se normaliza`() {
        assertEquals("https://facebook.com/vet", normalizeWebUrl(" facebook.com/vet "))
        assertEquals("http://x.com", normalizeWebUrl("http://x.com"))
        assertNull(normalizeWebUrl("  "))
    }
}
