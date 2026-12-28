CREATE UNIQUE INDEX uq_certificates_active_lot ON certificates (lot_id) WHERE status = 'ACTIVE';
