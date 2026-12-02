package org.http4k.connect.amazon.kms

import com.squareup.moshi.JsonAdapter
import org.http4k.connect.amazon.kms.model.CustomerMasterKeySpec
import org.http4k.connect.amazon.kms.model.EncryptionAlgorithm
import org.http4k.connect.amazon.kms.model.KeyUsage
import org.http4k.connect.amazon.kms.model.SigningAlgorithm
import org.http4k.format.AwsMoshiBuilder
import org.http4k.format.ConfigurableMoshi
import org.http4k.format.value
import se.ansman.kotshi.KotshiJsonAdapterFactory

object KMSMoshi : ConfigurableMoshi(
    AwsMoshiBuilder(KMSJsonAdapterFactory)
        .value(CustomerMasterKeySpec)
        .value(EncryptionAlgorithm)
        .value(KeyUsage)
        .value(SigningAlgorithm)
        .done()
)

@KotshiJsonAdapterFactory
object KMSJsonAdapterFactory : JsonAdapter.Factory by KotshiKMSJsonAdapterFactory
