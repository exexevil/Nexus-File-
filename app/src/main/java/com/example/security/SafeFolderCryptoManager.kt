package com.example.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.documentfile.provider.DocumentFile
import com.example.database.SafeFolderDao
import com.example.database.SafeFolderEntryEntity
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

interface MasterKeyProvider {
  fun getOrCreateMasterKey(): SecretKey
}

class AndroidKeystoreMasterKeyProvider(
  private val keyAlias: String = "aether_safe_folder_master_aes256",
) : MasterKeyProvider {

  override fun getOrCreateMasterKey(): SecretKey {
    val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    val existing = ks.getKey(keyAlias, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    val spec = KeyGenParameterSpec.Builder(
      keyAlias,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(false) // Required so we can supply per-chunk derived unique IVs cleanly
      .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }
}

object PinHasher {
  private const val ITERATIONS = 120_000
  private const val KEY_LENGTH_BITS = 256

  fun generateSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

  fun hashPin(pin: String, salt: ByteArray): String {
    val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val bytes = factory.generateSecret(spec).encoded
    spec.clearPassword()
    return Base64.encodeToString(bytes, Base64.NO_WRAP)
  }

  fun verifyPin(pin: String, saltBase64: String, expectedHashBase64: String): Boolean {
    val salt = runCatching { Base64.decode(saltBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
    val expected = runCatching { Base64.decode(expectedHashBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
    val actual = runCatching { Base64.decode(hashPin(pin, salt), Base64.NO_WRAP) }.getOrNull() ?: return false
    return MessageDigest.isEqual(actual, expected)
  }
}

sealed class SafeImportOutcome {
  data class Imported(val entry: SafeFolderEntryEntity, val sourceUriToOptionalDelete: String) : SafeImportOutcome()
  data class Failed(val reason: String) : SafeImportOutcome()
}

sealed class SafeRestoreOutcome {
  data class Restored(val destinationUri: String) : SafeRestoreOutcome()
  data class Failed(val reason: String) : SafeRestoreOutcome()
}

class SafeFolderCryptoManager(
  private val context: Context,
  private val safeFolderDao: SafeFolderDao,
  private val keyProvider: MasterKeyProvider = AndroidKeystoreMasterKeyProvider(),
) {
  private val vaultDir: File by lazy {
    File(context.noBackupFilesDir, "safe_folder").apply { mkdirs() }
  }

  private val secureRandom = SecureRandom()

  fun observeEntries(): Flow<List<SafeFolderEntryEntity>> = safeFolderDao.observeEntries()

  suspend fun importFile(item: FileItem): SafeImportOutcome = withContext(Dispatchers.IO) {
    val entryId = UUID.randomUUID().toString()
    val encFileName = "$entryId.vault"
    val encFile = File(vaultDir, encFileName)
    var encThumbName: String? = null
    var thumbNonceB64: String? = null

    try {
      val masterKey = keyProvider.getOrCreateMasterKey()
      val baseNonce = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
      val srcUri = Uri.parse(item.uriString)

      val originalSha256 = openUriInput(srcUri).use { input ->
        FileOutputStream(encFile).use { output ->
          encryptStreamChunked(input, output, masterKey, baseNonce)
        }
      }

      // Verify file exists and decrypts cleanly with GCM auth tag verification before recording metadata
      verifyEncryptedFileIntegrity(encFile, masterKey, originalSha256)

      // Generate encrypted thumbnail strictly in memory (no plaintext thumbnail written to disk)
      if (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS) {
        val thumbBytes = createInMemoryThumbnail(srcUri, item.category == FileCategory.VIDEOS)
        if (thumbBytes != null) {
          val thumbNonce = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
          val cipher = Cipher.getInstance(TRANSFORMATION)
          cipher.init(Cipher.ENCRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, thumbNonce))
          val cipherThumb = cipher.doFinal(thumbBytes)
          encThumbName = "$entryId.thumb.vault"
          File(vaultDir, encThumbName).writeBytes(cipherThumb)
          thumbNonceB64 = Base64.encodeToString(thumbNonce, Base64.NO_WRAP)
        }
      }

      val entity = SafeFolderEntryEntity(
        entryId = entryId,
        encryptedFileName = encFileName,
        encryptedThumbName = encThumbName,
        originalName = item.name,
        originalMimeType = item.mimeType,
        originalSizeBytes = item.sizeBytes,
        originalRelativePath = item.relativePath.ifBlank { item.bucketName },
        nonceBase64 = Base64.encodeToString(baseNonce, Base64.NO_WRAP),
        thumbNonceBase64 = thumbNonceB64,
        originalSha256 = originalSha256,
        importedAt = System.currentTimeMillis(),
      )
      safeFolderDao.insert(entity)
      SafeImportOutcome.Imported(entity, item.uriString)
    } catch (e: Exception) {
      encFile.delete()
      encThumbName?.let { File(vaultDir, it).delete() }
      SafeImportOutcome.Failed(e.message ?: "Encryption failed; original file untouched.")
    }
  }

  suspend fun deleteOriginalAfterUserConfirm(uriString: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val uri = Uri.parse(uriString)
      when {
        uri.scheme == "file" -> File(uri.path!!).delete()
        android.provider.DocumentsContract.isDocumentUri(context, uri) ->
          android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
        else -> context.contentResolver.delete(uri, null, null) > 0
      }
    }.getOrDefault(false)
  }

  suspend fun decryptThumbnail(entry: SafeFolderEntryEntity): ByteArray? = withContext(Dispatchers.IO) {
    val thumbName = entry.encryptedThumbName ?: return@withContext null
    val nonceB64 = entry.thumbNonceBase64 ?: return@withContext null
    val thumbFile = File(vaultDir, thumbName)
    if (!thumbFile.exists()) return@withContext null

    runCatching {
      val masterKey = keyProvider.getOrCreateMasterKey()
      val nonce = Base64.decode(nonceB64, Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, nonce))
      cipher.doFinal(thumbFile.readBytes())
    }.getOrNull()
  }

  suspend fun decryptToBytesLimited(entry: SafeFolderEntryEntity, maxBytes: Int = 4 * 1024 * 1024): Result<ByteArray> =
    withContext(Dispatchers.IO) {
      runCatching {
        val encFile = File(vaultDir, entry.encryptedFileName)
        require(encFile.exists()) { "Encrypted vault file missing." }
        val masterKey = keyProvider.getOrCreateMasterKey()
        val out = ByteArrayOutputStream()
        FileInputStream(encFile).use { input ->
          decryptStreamChunked(input, out, masterKey, verifyLimitBytes = maxBytes)
        }
        out.toByteArray()
      }
    }

  suspend fun restoreToTree(
    entry: SafeFolderEntryEntity,
    destinationTreeUri: Uri,
    removeFromVaultAfterVerify: Boolean = true,
  ): SafeRestoreOutcome = withContext(Dispatchers.IO) {
    val encFile = File(vaultDir, entry.encryptedFileName)
    if (!encFile.exists()) {
      return@withContext SafeRestoreOutcome.Failed("Encrypted file is missing from Safe Folder storage.")
    }

    var createdUri: Uri? = null
    try {
      val masterKey = keyProvider.getOrCreateMasterKey()
      val dir = DocumentFile.fromTreeUri(context, destinationTreeUri)
        ?: return@withContext SafeRestoreOutcome.Failed("Selected destination folder is not writable.")
      val existing = dir.listFiles().mapNotNull { it.name }.toSet()
      val targetName = FormatUtils.generateNonConflictingName(entry.originalName, existing)
      val outDoc = dir.createFile(entry.originalMimeType.ifBlank { "application/octet-stream" }, targetName)
        ?: return@withContext SafeRestoreOutcome.Failed("Destination provider declined creating $targetName.")
      createdUri = outDoc.uri

      val restoredSha = FileInputStream(encFile).use { input ->
        context.contentResolver.openOutputStream(outDoc.uri)?.use { output ->
          decryptStreamChunked(input, output, masterKey)
        } ?: throw IllegalStateException("Cannot open destination stream.")
      }

      if (restoredSha != entry.originalSha256) {
        android.provider.DocumentsContract.deleteDocument(context.contentResolver, outDoc.uri)
        return@withContext SafeRestoreOutcome.Failed("Integrity verification failed; encrypted copy retained.")
      }

      if (removeFromVaultAfterVerify) {
        permanentlyDeleteEntry(entry)
      }
      SafeRestoreOutcome.Restored(outDoc.uri.toString())
    } catch (e: AEADBadTagException) {
      createdUri?.let { runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, it) } }
      SafeRestoreOutcome.Failed("Authentication tag check failed (file corrupted or key unavailable).")
    } catch (e: Exception) {
      createdUri?.let { runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, it) } }
      SafeRestoreOutcome.Failed(e.message ?: "Restore failed.")
    }
  }

  suspend fun permanentlyDeleteEntry(entry: SafeFolderEntryEntity) = withContext(Dispatchers.IO) {
    File(vaultDir, entry.encryptedFileName).delete()
    entry.encryptedThumbName?.let { File(vaultDir, it).delete() }
    safeFolderDao.deleteById(entry.entryId)
  }

  private fun openUriInput(uri: Uri): InputStream {
    return if (uri.scheme == "file") {
      FileInputStream(File(uri.path ?: throw IllegalArgumentException("Missing file path")))
    } else {
      context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Unable to read source URI: $uri")
    }
  }

  private fun encryptStreamChunked(
    input: InputStream,
    output: OutputStream,
    key: SecretKey,
    baseNonce: ByteArray,
  ): String {
    val dos = DataOutputStream(output)
    dos.write(MAGIC)
    dos.write(baseNonce)

    val sha = MessageDigest.getInstance("SHA-256")
    val buf = ByteArray(CHUNK_SIZE_BYTES)
    var chunkIndex = 0L

    while (true) {
      val read = input.read(buf)
      if (read <= 0) break
      sha.update(buf, 0, read)
      val chunkIv = deriveChunkIv(baseNonce, chunkIndex++)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, chunkIv))
      val encrypted = cipher.doFinal(buf, 0, read)
      dos.writeInt(encrypted.size)
      dos.write(encrypted)
    }
    // End-of-stream marker
    dos.writeInt(-1)
    dos.flush()
    return sha.digest().joinToString("") { "%02x".format(it) }
  }

  private fun verifyEncryptedFileIntegrity(encFile: File, key: SecretKey, expectedSha256: String) {
    val actualSha = FileInputStream(encFile).use { input ->
      decryptStreamChunked(input, nullOutputStreamCompat(), key)
    }
    if (actualSha != expectedSha256) {
      throw IllegalStateException("Encrypted file verification mismatch.")
    }
  }

  private fun decryptStreamChunked(
    input: InputStream,
    output: OutputStream,
    key: SecretKey,
    verifyLimitBytes: Int = Int.MAX_VALUE,
  ): String {
    val dis = DataInputStream(input)
    val magic = ByteArray(4)
    dis.readFully(magic)
    require(magic.contentEquals(MAGIC)) { "Corrupted or unsupported Safe Folder file format." }

    val baseNonce = ByteArray(GCM_IV_BYTES)
    dis.readFully(baseNonce)

    val sha = MessageDigest.getInstance("SHA-256")
    var chunkIndex = 0L
    var totalWritten = 0

    while (true) {
      val len = dis.readInt()
      if (len == -1) break
      require(len in 17..(CHUNK_SIZE_BYTES + 64)) { "Corrupted chunk length: $len" }
      val cipherBytes = ByteArray(len)
      dis.readFully(cipherBytes)

      val chunkIv = deriveChunkIv(baseNonce, chunkIndex++)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, chunkIv))
      val plain = cipher.doFinal(cipherBytes) // Throws AEADBadTagException if tampered/corrupted
      sha.update(plain)
      if (totalWritten < verifyLimitBytes) {
        val toWrite = minOf(plain.size, verifyLimitBytes - totalWritten)
        output.write(plain, 0, toWrite)
        totalWritten += toWrite
      }
    }
    output.flush()
    return sha.digest().joinToString("") { "%02x".format(it) }
  }

  private fun deriveChunkIv(baseNonce: ByteArray, chunkIndex: Long): ByteArray {
    val iv = baseNonce.copyOf()
    val indexBytes = ByteBuffer.allocate(8).putLong(chunkIndex).array()
    for (i in 0 until 8) {
      iv[4 + i] = (iv[4 + i].toInt() xor indexBytes[i].toInt()).toByte()
    }
    return iv
  }

  private fun createInMemoryThumbnail(uri: Uri, isVideo: Boolean): ByteArray? {
    return runCatching {
      val bitmap: Bitmap? = if (isVideo) {
        val retriever = MediaMetadataRetriever()
        try {
          if (uri.scheme == "file") retriever.setDataSource(uri.path)
          else retriever.setDataSource(context, uri)
          retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
          retriever.release()
        }
      } else {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openUriInput(uri).use { BitmapFactory.decodeStream(it, null, opts) }
        val sample = maxOf(1, maxOf(opts.outWidth, opts.outHeight) / 256)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        openUriInput(uri).use { BitmapFactory.decodeStream(it, null, decodeOpts) }
      }
      if (bitmap == null) return@runCatching null
      val baos = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.JPEG, 78, baos)
      bitmap.recycle()
      baos.toByteArray()
    }.getOrNull()
  }

  private fun nullOutputStreamCompat(): OutputStream = object : OutputStream() {
    override fun write(b: Int) {}
    override fun write(b: ByteArray, off: Int, len: Int) {}
  }

  companion object {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val CHUNK_SIZE_BYTES = 256 * 1024
    private val MAGIC = byteArrayOf('A'.code.toByte(), 'E'.code.toByte(), 'G'.code.toByte(), '1'.code.toByte())
  }
}
