package cgeo.geocaching.contacts;

import cgeo.geocaching.R;
import cgeo.geocaching.activity.ActivityMixin;
import cgeo.geocaching.utils.ClipboardUtils;
import cgeo.geocaching.utils.LocalizationUtils;

import android.annotation.SuppressLint;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.provider.ContactsContract;

public class ContactsUtils {

    private ContactsUtils() {
        //no instances
    }

    public static void searchInContacts(final Context context, final String searchTerm) {

        // Create an ACTION_SEARCH intent targeted specifically at contacts apps.
        @SuppressLint("UnsafeImplicitIntentLaunch")  // trying to filter further for contact apps proved difficult
        final Intent searchIntent = new Intent(Intent.ACTION_SEARCH);

        searchIntent.putExtra(SearchManager.QUERY, searchTerm);
        searchIntent.setType(ContactsContract.Contacts.CONTENT_TYPE);

        try {
            // Launch the default contacts app with the pre-filled search query
            context.startActivity(searchIntent);
        } catch (ActivityNotFoundException e) {
            // Fallback: Open the general contacts view if ACTION_SEARCH is not supported by the installed app
            final Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI);
            try {
                //copy search term to clipboard
                ClipboardUtils.copyToClipboard(searchTerm);
                //start activity
                context.startActivity(fallbackIntent);
            } catch (ActivityNotFoundException ex) {
                ActivityMixin.showToast(context, LocalizationUtils.getString(R.string.contact_not_found, searchTerm));
            }
        }
    }
}
