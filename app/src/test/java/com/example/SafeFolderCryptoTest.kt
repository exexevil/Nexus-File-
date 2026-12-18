package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.database.AetherDatabase
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.security.MasterKeyProvider
import com.example.security.PinHasher
import com.example.security.SafeFolderCryptoManager
import com.example.security.SafeImportOutcome
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SafeFolderCryptoTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  private lateinit var context: Context
  private lateinit var db: AetherDatabase

  private val inMemoryKey: SecretKey = KeyGenerator.getInstance("AES").apply {
    init(256)
  }.generateKey()

  private val testKeyProvider = object : MasterKeyProvider {
    override fun getOrCreateMasterKey(): SecretKey = inMemoryKey
  }

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java)
      .allowMainThreadQueries()
      .build()
  }

  @After
  fun teardown() {
    db.close()
  }

  @Test
  fun pinHasher_hashesWithPbkdf2AndVerifiesCorrectly() {
    val salt = PinHasher.generateSalt()
    val saltB64 = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP)
    val hash = PinHasher.hashPin("749201", salt)

    assertTrue(PinHasher.verifyPin("749201", saltB64, hash))
    assertFalse(PinHasher.verifyPin("749202", saltB64, hash))
    assertFalse(PinHasher.verifyPin("", saltB64, hash))
  }

  @Test
  fun safeFolderCrypto_encryptsMultiChunkFileVerifiesAndRejectsTampering() = runTest {
    // > 300 KB ensures multi-chunk IV derivation is exercised
    val payload = ByteArray(310 * 1024) { idx -> ((idx * 31) % 251).toByte() }
    val sourceFile = tempFolder.newFile("confidential_contract.bin").apply {
      writeBytes(payload)
    }
    val item = FileItem(
      uriString = Uri.fromFile(sourceFile).toString(),
      name = sourceFile.name,
      extension = "bin",
      mimeType = "application/octet-stream",
      category = FileCategory.OTHER,
      sizeBytes = payload.size.toLong(),
      dateModifiedMillis = sourceFile.lastModified(),
      relativePath = "Documents",
      isMediaStoreItem = false,
    )

    val manager = SafeFolderCryptoManager(context, db.safeFolderDao(), testKeyProvider)
    val importOutcome = manager.importFile(item)
    assertTrue(importOutcome is SafeImportOutcome.Imported)
    val entry = (importOutcome as SafeImportOutcome.Imported).entry

    // Original must NOT be deleted automatically during import
    assertTrue("Original must remain intact until explicit user confirmation", sourceFile.exists())

    // Encrypted bytes must decrypt identically
    val decrypted = manager.decryptToBytesLimited(entry, maxBytes = payload.size + 1024)
    assertTrue(decrypted.isSuccess)
    assertArrayEquals(payload, decrypted.getOrThrow())

    // Tamper 1 byte of ciphertext on disk and verify GCM authentication tag failure
    val vaultFile = File(File(context.noBackupFilesDir, "safe_folder"), entry.encryptedFileName)
    assertTrue(vaultFile.exists())
    val raw = vaultFile.readBytes()
    raw[raw.size - 20] = (raw[raw.size - 20].toInt() xor 0xFF).toByte()
    vaultFile.writeBytes(raw)

    val tamperedDecrypt = manager.decryptToBytesLimited(entry, maxBytes = payload.size + 1024)
    assertTrue("Tampered GCM ciphertext must fail authentication check", tamperedDecrypt.isFailure)
  }
}
