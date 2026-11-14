package dev.pivi.widgets.feature.mail

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import javax.inject.Singleton

/**
 * Binds Gmail as the mail source; tests use a fake instead. The Gmail client wraps its own
 * HttpClient, so it does not clash with the weather's.
 */
@Module
@InstallIn(SingletonComponent::class)
internal interface MailModule {
  @Binds fun mailSource(source: GmailSource): MailSource

  companion object {
    @Provides
    @Singleton
    fun gmailClient(): GmailClient = GmailClient(HttpClient(Android) { gmailDefaults() })
  }
}
