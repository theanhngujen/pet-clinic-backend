-- Whether the Service requires anesthesia, surgical or not. It is read when the Service is added to a Visit.
alter table catalog.service add column requires_anesthesia boolean not null default false;
alter table catalog.service alter column requires_anesthesia drop default;
