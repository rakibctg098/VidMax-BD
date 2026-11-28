VidMax BD - Phase 3 Search Integration

Included:
- INTERNET permission (HTTPS cleartext disabled)
- MVVM SearchViewModel and SearchRepository
- Apple iTunes Search API adapter for music metadata and official preview URLs
- Internet Archive Advanced Search adapter for public video records
- Own HTTPS catalog adapter with documented JSON contract
- Search results UI with thumbnails and source status

Own Catalog API:
GET https://YOUR-HOST/search?q=term&type=all|video|music

Expected JSON:
{
  "items": [
    {
      "id": "media-001",
      "title": "My video",
      "description": "Description",
      "thumbnailUrl": "https://example.com/thumb.jpg",
      "mediaUrl": "https://example.com/watch/media-001",
      "mediaType": "video",
      "durationSeconds": 120,
      "downloadable": false,
      "downloadUrl": ""
    }
  ]
}

Only HTTPS URLs are accepted. The own catalog URL is currently read from
SharedPreferences key "own_catalog_url"; a Settings editor for this URL is
planned as a follow-up. No third-party source is treated as downloadable.
This phase provides search/discovery and opens the provider page; it does
not implement a downloader or bypass provider restrictions.

After extracting, run: bash apply-settings-hook.sh
This adds the own-catalog URL editor to the existing Settings screen without replacing the rest of Screens.kt.
