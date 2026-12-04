from dataclasses import replace

from app.storage.memory import MemorySubscriptionStore


def activate(store: MemorySubscriptionStore, record) -> None:
    """Simulate the verification flow that is not built yet: the record is
    rewritten as ACTIVE inside the store. Used for the simulated channels."""
    store._items[record.id] = replace(record, status="ACTIVE")


def test_web_is_active_and_contact_channels_stay_pending() -> None:
    store = MemorySubscriptionStore()
    web = store.create(language="fr", province_code="TET", channel="web", destination="Tétouan")
    sms = store.create(language="fr", province_code="TET", channel="sms", destination="+212600000000")
    email = store.create(language="fr", province_code="TET", channel="email", destination="a@b.co")
    push = store.create(language="fr", province_code="TET", channel="push", destination="123456")

    assert web.status == "ACTIVE"
    assert {sms.status, email.status, push.status} == {"PENDING_VERIFICATION"}


def test_dispatch_selection_requires_active_status_and_matching_zone() -> None:
    store = MemorySubscriptionStore()
    web = store.create(language="fr", province_code="TET", channel="web", destination="Tétouan")
    sms = store.create(language="fr", province_code="TET", channel="sms", destination="+212600000000")
    email = store.create(language="fr", province_code="TET", channel="email", destination="a@b.co")
    push = store.create(language="fr", province_code="TET", channel="push", destination="123456")

    # Fictive active subscriptions demonstrate the simulated channels.
    for record in (sms, email, push):
        activate(store, record)
    matched = store.list_matching("TET")
    assert {record.channel for record in matched} == {"web", "sms", "email", "push"}

    # A pending subscription never matches, even in the right zone.
    pending = store.create(language="fr", province_code="TET", channel="sms", destination="+212600000001")
    assert pending.id not in {record.id for record in store.list_matching("TET")}

    # Another zone is excluded.
    other = store.create(language="fr", province_code="RAB", channel="web", destination="Rabat")
    assert other.id not in {record.id for record in store.list_matching("TET")}

    # The language filter only narrows the active matches.
    assert {record.id for record in store.list_matching("TET", "fr")} == {
        record.id for record in matched
    }
    arabic = store.create(language="ar", province_code="TET", channel="web", destination="Tétouan")
    assert arabic.id not in {record.id for record in store.list_matching("TET", "fr")}
