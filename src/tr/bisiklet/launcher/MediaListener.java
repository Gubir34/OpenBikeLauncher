package tr.bisiklet.launcher;

import android.service.notification.NotificationListenerService;

/**
 * Boş bildirim dinleyicisi. Tek amacı, MediaSessionManager.getActiveSessions() için gereken
 * "bildirim erişimi" iznini almak; böylece çalan şarkının adı gösterilebilir. Bildirimleri okumaz.
 */
public class MediaListener extends NotificationListenerService { }
