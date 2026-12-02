--
-- PostgreSQL database dump
--


-- Dumped from database version 18.3
-- Dumped by pg_dump version 18.3

-- Started on 2026-12-02 00:10:59

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SET search_path TO public;
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- TOC entry 271 (class 1255 OID 123371)
-- Name: fn_actualizar_estados_pago(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_actualizar_estados_pago() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_id_compra INTEGER;
    v_id_cuota INTEGER;
BEGIN

    -- Determinar qué registro debemos recalcular.
    IF TG_OP = 'DELETE' THEN
        v_id_compra := OLD.id_compra;
        v_id_cuota := OLD.id_cuota;
    ELSE
        v_id_compra := NEW.id_compra;
        v_id_cuota := NEW.id_cuota;
    END IF;


    -- =========================================================
    -- 1. ACTUALIZAR ESTADO DE LA CUOTA
    -- =========================================================
    IF v_id_cuota IS NOT NULL THEN

        UPDATE plan_pago_cuota c
        SET estado_pago =
            CASE
                WHEN COALESCE(
                    (
                        SELECT SUM(
                            d.monto_compensatorio
                            + d.monto_capital
                        )
                        FROM detalle_pago_prelacion d
                        WHERE d.id_cuota = c.id_cuota
                    ),
                    0
                ) >= c.cuota_fija
                THEN 'PAGADA'

                WHEN c.fecha_vencimiento < CURRENT_DATE
                THEN 'VENCIDA'

                ELSE 'PENDIENTE'
            END
        WHERE c.id_cuota = v_id_cuota;

    END IF;


    -- =========================================================
    -- 2. ACTUALIZAR ESTADO DE LA COMPRA
    -- =========================================================
    UPDATE compra_credito cc
    SET estado =
        CASE

            -- Compra financiada en cuotas:
            -- estará pagada cuando TODAS las cuotas estén pagadas.
            WHEN cc.modalidad_pago = 'CUOTAS'
                 AND EXISTS (
                     SELECT 1
                     FROM plan_pago_cuota pc
                     WHERE pc.id_compra = cc.id_compra
                 )
                 AND NOT EXISTS (
                     SELECT 1
                     FROM plan_pago_cuota pc
                     WHERE pc.id_compra = cc.id_compra
                       AND pc.estado_pago <> 'PAGADA'
                 )
            THEN 'PAGADA'


            -- Compra FIN_DE_MES:
            -- estará pagada cuando lo distribuido cubra
            -- la obligación registrada.
            WHEN cc.modalidad_pago = 'FIN_DE_MES'
                 AND COALESCE(
                     (
                         SELECT SUM(d.monto_compensatorio + d.monto_capital)
                         FROM detalle_pago_prelacion d
                         WHERE d.id_compra = cc.id_compra
                           AND d.id_cuota IS NULL
                     ),
                     0
                 )
                 >=
                 COALESCE(
                     (
                         SELECT dec.total_linea
                         FROM detalle_estado_cuenta dec
                         INNER JOIN estado_cuenta ec
                             ON ec.id_estado_cuenta =
                                dec.id_estado_cuenta
                         WHERE dec.id_compra = cc.id_compra
                           AND dec.id_cuota IS NULL
                         ORDER BY ec.fecha_corte DESC
                         LIMIT 1
                     ),
                     cc.monto_total
                 )
            THEN 'PAGADA'


            -- Compra FIN_DE_MES vencida
            WHEN cc.modalidad_pago = 'FIN_DE_MES'
                 AND cc.fecha_pago_correspondiente < CURRENT_DATE
            THEN 'VENCIDA'


            -- Compra en cuotas con alguna cuota vencida
            WHEN cc.modalidad_pago = 'CUOTAS'
                 AND EXISTS (
                     SELECT 1
                     FROM plan_pago_cuota pc
                     WHERE pc.id_compra = cc.id_compra
                       AND pc.fecha_vencimiento < CURRENT_DATE
                       AND pc.estado_pago <> 'PAGADA'
                 )
            THEN 'VENCIDA'

            ELSE 'VIGENTE'
        END

    WHERE cc.id_compra = v_id_compra;


    -- =========================================================
    -- 3. ACTUALIZAR ESTADO DEL ESTADO DE CUENTA
    -- =========================================================
    UPDATE estado_cuenta ec
    SET estado =
        CASE

            WHEN COALESCE(
                (
                    SELECT SUM(
                        CASE

                            -- Línea correspondiente a una cuota
                            WHEN dec.id_cuota IS NOT NULL THEN
                                COALESCE(
                                    (
                                        SELECT SUM(d.monto_compensatorio + d.monto_capital)
                                        FROM detalle_pago_prelacion d
                                        WHERE d.id_cuota =
                                              dec.id_cuota
                                    ),
                                    0
                                )

                            -- Línea FIN_DE_MES
                            ELSE
                                COALESCE(
                                    (
                                        SELECT SUM(d.monto_compensatorio + d.monto_capital)
                                        FROM detalle_pago_prelacion d
                                        WHERE d.id_compra =
                                              dec.id_compra
                                          AND d.id_cuota IS NULL
                                    ),
                                    0
                                )

                        END
                    )
                    FROM detalle_estado_cuenta dec
                    WHERE dec.id_estado_cuenta =
                          ec.id_estado_cuenta
                ),
                0
            ) >= ec.total_exigible

            THEN 'PAGADO'


            WHEN ec.fecha_pago < CURRENT_DATE
            THEN 'VENCIDO'

            ELSE 'PENDIENTE'

        END

    WHERE EXISTS (
        SELECT 1
        FROM detalle_estado_cuenta dec
        WHERE dec.id_estado_cuenta = ec.id_estado_cuenta
          AND dec.id_compra = v_id_compra
    );


    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    ELSE
        RETURN NEW;
    END IF;

END;
$$;


ALTER FUNCTION public.fn_actualizar_estados_pago() OWNER TO postgres;

--
-- TOC entry 273 (class 1255 OID 131170)
-- Name: fn_actualizar_vencimientos(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_actualizar_vencimientos() RETURNS void
    LANGUAGE plpgsql
    AS $$
BEGIN

    UPDATE plan_pago_cuota
    SET estado_pago = 'VENCIDA'
    WHERE estado_pago = 'PENDIENTE'
      AND fecha_vencimiento < CURRENT_DATE;

    UPDATE estado_cuenta
    SET estado = 'VENCIDO'
    WHERE estado = 'PENDIENTE'
      AND fecha_pago < CURRENT_DATE;

    UPDATE compra_credito cc
    SET estado = 'VENCIDA'
    WHERE cc.estado = 'VIGENTE'
      AND (
          (
              cc.modalidad_pago = 'FIN_DE_MES'
              AND cc.fecha_pago_correspondiente
                  < CURRENT_DATE
          )
          OR
          (
              cc.modalidad_pago = 'CUOTAS'
              AND EXISTS (
                  SELECT 1
                  FROM plan_pago_cuota pc
                  WHERE pc.id_compra = cc.id_compra
                    AND pc.estado_pago = 'VENCIDA'
              )
          )
      );

END;
$$;


ALTER FUNCTION public.fn_actualizar_vencimientos() OWNER TO postgres;

--
-- TOC entry 254 (class 1255 OID 139380)
-- Name: fn_auditar_cambios_cliente(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_auditar_cambios_cliente() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    INSERT INTO auditoria_financiera (tabla_afectada, accion, registro_id, detalle_previo, detalle_nuevo)
    VALUES (TG_TABLE_NAME, TG_OP, NEW.id_cliente, row_to_json(OLD)::TEXT, row_to_json(NEW)::TEXT);
    RETURN NEW;
END;
$$;


ALTER FUNCTION public.fn_auditar_cambios_cliente() OWNER TO postgres;

--
-- TOC entry 275 (class 1255 OID 131175)
-- Name: fn_auditar_compra_financiera(integer); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_auditar_compra_financiera(p_id integer DEFAULT NULL::integer) RETURNS TABLE(id_compra integer, problema text)
    LANGUAGE sql STABLE
    SET search_path TO 'public', 'pg_temp'
    AS $$
    WITH c AS (
        SELECT cc.*,
               COALESCE(cc.capital_capitalizado, cc.monto_total) AS capital
        FROM compra_credito cc
        WHERE p_id IS NULL OR cc.id_compra = p_id
    ), d AS (
        SELECT dc.id_compra, SUM(dc.subtotal) AS total
        FROM detalle_compra dc JOIN c ON c.id_compra = dc.id_compra
        GROUP BY dc.id_compra
    ), q AS (
        SELECT pc.*,
               LAG(pc.numero_cuota) OVER w AS numero_anterior,
               LAG(pc.saldo_insoluto) OVER w AS saldo_anterior,
               LAG(pc.fecha_vencimiento) OVER w AS fecha_anterior
        FROM plan_pago_cuota pc JOIN c ON c.id_compra = pc.id_compra
        WHERE c.modalidad_pago = 'CUOTAS' AND c.estado <> 'ANULADA'
        WINDOW w AS (PARTITION BY pc.id_compra ORDER BY pc.numero_cuota)
    ), a AS (
        SELECT q.id_compra, COUNT(*) AS cantidad, SUM(q.amortizacion) AS amortizado,
               MIN(q.numero_cuota) AS primera, MAX(q.numero_cuota) AS ultima
        FROM q GROUP BY q.id_compra
    )
    SELECT c.id_compra, 'Monto de compra distinto de la suma de subtotales'::TEXT
    FROM c LEFT JOIN d ON d.id_compra = c.id_compra
    WHERE c.monto_total <> COALESCE(d.total, 0)
    UNION ALL
    SELECT c.id_compra, 'Cantidad o numeración de cuotas incorrecta'
    FROM c LEFT JOIN a ON a.id_compra = c.id_compra
    WHERE c.modalidad_pago = 'CUOTAS' AND c.estado <> 'ANULADA'
      AND (COALESCE(a.cantidad, 0) <> c.numero_cuotas
        OR a.primera IS DISTINCT FROM 1
        OR a.ultima IS DISTINCT FROM c.numero_cuotas)
    UNION ALL
    SELECT c.id_compra, 'Amortización total distinta del capital financiado'
    FROM c LEFT JOIN a ON a.id_compra = c.id_compra
    WHERE c.modalidad_pago = 'CUOTAS' AND c.estado <> 'ANULADA'
      AND COALESCE(a.amortizado, 0) <> c.capital
    UNION ALL
    SELECT q.id_compra, 'Primer saldo inicial distinto del capital financiado'
    FROM q JOIN c ON c.id_compra = q.id_compra
    WHERE q.numero_cuota = 1 AND q.saldo_inicial <> c.capital
    UNION ALL
    SELECT q.id_compra, 'Cuota ' || q.numero_cuota || ': salto de numeración o saldo'
    FROM q
    WHERE q.numero_cuota > 1
      AND (q.numero_anterior IS DISTINCT FROM (q.numero_cuota - 1)
        OR q.saldo_inicial IS DISTINCT FROM q.saldo_anterior)
    UNION ALL
    SELECT q.id_compra, 'Cuota ' || q.numero_cuota || ': fecha no creciente'
    FROM q WHERE q.fecha_anterior IS NOT NULL AND q.fecha_vencimiento <= q.fecha_anterior
    UNION ALL
    SELECT q.id_compra, 'Cuota ' || q.numero_cuota || ': composición o saldo incorrecto'
    FROM q WHERE q.cuota_fija <> q.interes + q.amortizacion
                   OR q.saldo_insoluto <> q.saldo_inicial - q.amortizacion
    UNION ALL
    SELECT q.id_compra, 'Última cuota con saldo distinto de cero'
    FROM q JOIN c ON c.id_compra = q.id_compra
    WHERE q.numero_cuota = c.numero_cuotas AND q.saldo_insoluto <> 0;
$$;


ALTER FUNCTION public.fn_auditar_compra_financiera(p_id integer) OWNER TO postgres;

--
-- TOC entry 276 (class 1255 OID 131176)
-- Name: fn_auditar_estado_financiero(integer); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_auditar_estado_financiero(p_id integer DEFAULT NULL::integer) RETURNS TABLE(id_estado_cuenta integer, problema text)
    LANGUAGE sql STABLE
    SET search_path TO 'public', 'pg_temp'
    AS $$
    SELECT ec.id_estado_cuenta, 'Totales de cabecera distintos de sus detalles'::TEXT
    FROM estado_cuenta ec
    LEFT JOIN detalle_estado_cuenta d ON d.id_estado_cuenta = ec.id_estado_cuenta
    WHERE p_id IS NULL OR ec.id_estado_cuenta = p_id
    GROUP BY ec.id_estado_cuenta, ec.total_capital,
             ec.total_interes_compensatorio, ec.total_exigible
    HAVING ec.total_capital <> COALESCE(SUM(d.capital_exigible), 0)
        OR ec.total_interes_compensatorio <> COALESCE(SUM(d.interes_compensatorio), 0)
        OR ec.total_exigible <> COALESCE(SUM(d.total_linea), 0);
$$;


ALTER FUNCTION public.fn_auditar_estado_financiero(p_id integer) OWNER TO postgres;

--
-- TOC entry 255 (class 1255 OID 139382)
-- Name: fn_auditar_extornos_pago(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_auditar_extornos_pago() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    INSERT INTO auditoria_financiera (tabla_afectada, accion, registro_id, detalle_previo)
    VALUES (TG_TABLE_NAME, 'EXTORNO', OLD.id_pago, row_to_json(OLD)::TEXT);
    RETURN OLD;
END;
$$;


ALTER FUNCTION public.fn_auditar_extornos_pago() OWNER TO postgres;

--
-- TOC entry 253 (class 1255 OID 123408)
-- Name: fn_dias_periodo(character varying); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_dias_periodo(p_periodo character varying) RETURNS integer
    LANGUAGE plpgsql IMMUTABLE
    AS $$
DECLARE
    v_dias INTEGER;
BEGIN
    CASE UPPER(TRIM(p_periodo))
        WHEN 'ANUAL'       THEN v_dias := 360;
        WHEN 'SEMESTRAL'   THEN v_dias := 180;
        WHEN 'TRIMESTRAL'  THEN v_dias := 90;
        WHEN 'BIMESTRAL'   THEN v_dias := 60;
        WHEN 'MENSUAL'     THEN v_dias := 30;
        WHEN 'QUINCENAL'   THEN v_dias := 15;
        WHEN 'DIARIA'      THEN v_dias := 1;
        ELSE
            RAISE EXCEPTION
                'Periodo financiero no válido: %',
                p_periodo;
    END CASE;

    RETURN v_dias;
END;
$$;


ALTER FUNCTION public.fn_dias_periodo(p_periodo character varying) OWNER TO postgres;

--
-- TOC entry 256 (class 1255 OID 123409)
-- Name: fn_tasa_efectiva(character varying, numeric, character varying, character varying, integer); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_tasa_efectiva(p_tipo character varying, p_tasa numeric, p_periodo character varying, p_capitalizacion character varying, p_dias_objetivo integer) RETURNS numeric
    LANGUAGE plpgsql IMMUTABLE
    AS $$
DECLARE
    v_dias_periodo INTEGER;
    v_dias_capitalizacion INTEGER;
    v_m NUMERIC;
    v_n NUMERIC;
    v_resultado NUMERIC;
BEGIN

    IF p_dias_objetivo < 0 THEN
        RAISE EXCEPTION
            'Los días objetivo no pueden ser negativos.';
    END IF;

    IF p_tasa < 0 THEN
        RAISE EXCEPTION
            'La tasa no puede ser negativa.';
    END IF;

    IF p_dias_objetivo = 0 OR p_tasa = 0 THEN
        RETURN 0.000000000;
    END IF;

    v_dias_periodo := fn_dias_periodo(p_periodo);


    -- =========================================================
    -- TASA EFECTIVA
    -- =========================================================
    IF UPPER(p_tipo) = 'EFECTIVA' THEN

        v_resultado :=
            POWER(
                1 + p_tasa,
                p_dias_objetivo::NUMERIC
                / v_dias_periodo::NUMERIC
            ) - 1;


    -- =========================================================
    -- TASA NOMINAL
    -- =========================================================
    ELSIF UPPER(p_tipo) = 'NOMINAL' THEN

        IF p_capitalizacion IS NULL THEN
            RAISE EXCEPTION
                'Una tasa NOMINAL requiere periodo de capitalización.';
        END IF;

        v_dias_capitalizacion :=
            fn_dias_periodo(p_capitalizacion);

        v_m :=
            v_dias_periodo::NUMERIC
            / v_dias_capitalizacion::NUMERIC;

        v_n :=
            p_dias_objetivo::NUMERIC
            / v_dias_capitalizacion::NUMERIC;

        v_resultado :=
            POWER(
                1 + p_tasa / v_m,
                v_n
            ) - 1;

    ELSE
        RAISE EXCEPTION
            'Tipo de tasa no válido: %',
            p_tipo;
    END IF;

    RETURN ROUND(v_resultado, 9);

END;
$$;


ALTER FUNCTION public.fn_tasa_efectiva(p_tipo character varying, p_tasa numeric, p_periodo character varying, p_capitalizacion character varying, p_dias_objetivo integer) OWNER TO postgres;

--
-- TOC entry 262 (class 1255 OID 123410)
-- Name: fn_total_exigible_pago(integer, timestamp without time zone); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_total_exigible_pago(p_id_estado_cuenta integer, p_fecha_pago_real timestamp without time zone) RETURNS numeric
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_fecha_pago DATE;
    v_dias_mora INTEGER;
    v_total NUMERIC(14,2) := 0.00;

    v_tasa_dias_mora NUMERIC(12,9);
    v_mora NUMERIC(12,2);

    r RECORD;
BEGIN

    -- =========================================================
    -- 1. OBTENER FECHA DE PAGO PACTADA
    -- =========================================================
    SELECT ec.fecha_pago
    INTO v_fecha_pago
    FROM estado_cuenta ec
    WHERE ec.id_estado_cuenta = p_id_estado_cuenta;

    IF NOT FOUND THEN
        RAISE EXCEPTION
            'El estado de cuenta % no existe.',
            p_id_estado_cuenta;
    END IF;


    -- =========================================================
    -- 2. CALCULAR DÍAS DE MORA
    -- =========================================================
    v_dias_mora :=
        GREATEST(
            p_fecha_pago_real::DATE - v_fecha_pago,
            0
        );


    -- =========================================================
    -- 3. RECORRER LAS LÍNEAS DEL ESTADO DE CUENTA
    -- =========================================================
    FOR r IN

        SELECT
            dec.total_linea,

            cc.tipo_tasa_mora_aplicada,
            cc.tasa_mora_aplicada,
            cc.periodo_tasa_mora_aplicada,
            cc.capitalizacion_mora_aplicada

        FROM detalle_estado_cuenta dec

        INNER JOIN compra_credito cc
            ON dec.id_compra = cc.id_compra

        WHERE dec.id_estado_cuenta = p_id_estado_cuenta

    LOOP

        v_mora := 0.00;

        -- Solo existe mora si hubo atraso y la tasa es mayor a cero
        IF v_dias_mora > 0
           AND r.tasa_mora_aplicada > 0
        THEN

            v_tasa_dias_mora :=
                fn_tasa_efectiva(
                    r.tipo_tasa_mora_aplicada,
                    r.tasa_mora_aplicada,
                    r.periodo_tasa_mora_aplicada,
                    r.capitalizacion_mora_aplicada,
                    v_dias_mora
                );

            v_mora :=
                ROUND(
                    r.total_linea * v_tasa_dias_mora,
                    2
                );

        END IF;

        v_total :=
            v_total
            + r.total_linea
            + v_mora;

    END LOOP;

    RETURN ROUND(v_total, 2);

END;
$$;


ALTER FUNCTION public.fn_total_exigible_pago(p_id_estado_cuenta integer, p_fecha_pago_real timestamp without time zone) OWNER TO postgres;

--
-- TOC entry 277 (class 1255 OID 131177)
-- Name: fn_validar_compra_financiera(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_validar_compra_financiera() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'public', 'pg_temp'
    AS $$
DECLARE
    v_ids INTEGER[];
    v_id INTEGER;
    v_problema TEXT;
BEGIN
    IF TG_OP = 'INSERT' THEN v_ids := ARRAY[NEW.id_compra];
    ELSIF TG_OP = 'DELETE' THEN v_ids := ARRAY[OLD.id_compra];
    ELSE v_ids := ARRAY[OLD.id_compra, NEW.id_compra]; END IF;
    FOR v_id IN SELECT DISTINCT x FROM unnest(v_ids) AS t(x) ORDER BY x LOOP
        PERFORM 1 FROM compra_credito WHERE id_compra = v_id FOR NO KEY UPDATE;
        IF NOT FOUND THEN CONTINUE; END IF;
        SELECT a.problema INTO v_problema
        FROM fn_auditar_compra_financiera(v_id) a LIMIT 1;
        IF FOUND THEN
            RAISE EXCEPTION 'Compra %: %', v_id, v_problema;
        END IF;
    END LOOP;
    RETURN NULL;
END;
$$;


ALTER FUNCTION public.fn_validar_compra_financiera() OWNER TO postgres;

--
-- TOC entry 274 (class 1255 OID 131171)
-- Name: fn_validar_detalle_estado_cuenta(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_validar_detalle_estado_cuenta() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_cliente_estado INTEGER;
    v_tienda_estado INTEGER;
    v_cliente_compra INTEGER;
    v_tienda_compra INTEGER;
    v_modalidad VARCHAR(15);
BEGIN
    SELECT id_cliente, id_tienda
    INTO STRICT v_cliente_estado, v_tienda_estado
    FROM estado_cuenta
    WHERE id_estado_cuenta = NEW.id_estado_cuenta
    FOR SHARE;

    SELECT id_cliente, id_tienda, modalidad_pago
    INTO STRICT v_cliente_compra, v_tienda_compra,
                v_modalidad
    FROM compra_credito
    WHERE id_compra = NEW.id_compra
    FOR SHARE;

    IF v_cliente_estado <> v_cliente_compra
       OR v_tienda_estado <> v_tienda_compra THEN

        RAISE EXCEPTION
            'La compra no pertenece al cliente o tienda del estado de cuenta.';

    END IF;

    IF v_modalidad = 'CUOTAS'
       AND NEW.id_cuota IS NULL THEN

        RAISE EXCEPTION
            'Una compra en cuotas debe indicar la cuota correspondiente.';

    END IF;

    IF v_modalidad = 'FIN_DE_MES'
       AND NEW.id_cuota IS NOT NULL THEN

        RAISE EXCEPTION
            'Una compra a fin de mes no debe tener una cuota asociada.';

    END IF;

    RETURN NEW;
END;
$$;


ALTER FUNCTION public.fn_validar_detalle_estado_cuenta() OWNER TO postgres;

--
-- TOC entry 278 (class 1255 OID 131178)
-- Name: fn_validar_estado_financiero(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_validar_estado_financiero() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'public', 'pg_temp'
    AS $$
DECLARE
    v_ids INTEGER[];
    v_id INTEGER;
    v_problema TEXT;
BEGIN
    IF TG_OP = 'INSERT' THEN v_ids := ARRAY[NEW.id_estado_cuenta];
    ELSIF TG_OP = 'DELETE' THEN v_ids := ARRAY[OLD.id_estado_cuenta];
    ELSE v_ids := ARRAY[OLD.id_estado_cuenta, NEW.id_estado_cuenta]; END IF;
    FOR v_id IN SELECT DISTINCT x FROM unnest(v_ids) AS t(x) ORDER BY x LOOP
        PERFORM 1 FROM estado_cuenta WHERE id_estado_cuenta = v_id FOR NO KEY UPDATE;
        IF NOT FOUND THEN CONTINUE; END IF;
        SELECT a.problema INTO v_problema
        FROM fn_auditar_estado_financiero(v_id) a LIMIT 1;
        IF FOUND THEN
            RAISE EXCEPTION 'Estado de cuenta %: %', v_id, v_problema;
        END IF;
    END LOOP;
    RETURN NULL;
END;
$$;


ALTER FUNCTION public.fn_validar_estado_financiero() OWNER TO postgres;

--
-- TOC entry 272 (class 1255 OID 123383)
-- Name: fn_validar_limite_credito(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_validar_limite_credito() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_limite_credito NUMERIC(12,2);
    v_credito_utilizado NUMERIC(14,2);
    v_credito_disponible NUMERIC(14,2);
    v_exposicion NUMERIC(14,2);
    v_id_excluir INTEGER;
BEGIN
    -- Las compras pagadas o anuladas no consumen crédito.
    IF NEW.estado IN ('PAGADA', 'ANULADA') THEN
        RETURN NEW;
    END IF;

    IF TG_OP = 'UPDATE' THEN
        v_id_excluir := OLD.id_compra;

        -- No revalidar cambios que no modifican la exposición.
        IF OLD.estado IN ('VIGENTE', 'VENCIDA')
           AND OLD.id_cliente = NEW.id_cliente
           AND OLD.id_tienda = NEW.id_tienda
           AND OLD.modalidad_pago = NEW.modalidad_pago
           AND OLD.monto_total = NEW.monto_total
           AND OLD.capital_capitalizado IS NOT DISTINCT FROM
               NEW.capital_capitalizado
        THEN
            RETURN NEW;
        END IF;
    END IF;

    SELECT limite_credito
    INTO v_limite_credito
    FROM cliente_credito
    WHERE id_cliente = NEW.id_cliente
      AND id_tienda = NEW.id_tienda
      AND estado = TRUE
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION
            'El cliente no existe, está inactivo o no pertenece a la tienda.';
    END IF;

    SELECT COALESCE(
        SUM(
            CASE
                WHEN cc.modalidad_pago = 'FIN_DE_MES'
                THEN cc.monto_total

                WHEN cc.modalidad_pago = 'CUOTAS'
                THEN COALESCE(
                    (
                        SELECT CASE
                            WHEN COUNT(*) > 0
                            THEN COALESCE(
                                SUM(pc.amortizacion)
                                FILTER (
                                    WHERE pc.estado_pago
                                    IN ('PENDIENTE', 'VENCIDA')
                                ), 0
                            )
                        END
                        FROM plan_pago_cuota pc
                        WHERE pc.id_compra = cc.id_compra
                    ),
                    cc.capital_capitalizado,
                    cc.monto_total
                )
                ELSE 0
            END
        ), 0
    )
    INTO v_credito_utilizado
    FROM compra_credito cc
    WHERE cc.id_cliente = NEW.id_cliente
      AND cc.id_tienda = NEW.id_tienda
      AND cc.estado IN ('VIGENTE', 'VENCIDA')
      AND cc.id_compra IS DISTINCT FROM v_id_excluir;

    IF NEW.modalidad_pago = 'FIN_DE_MES' THEN
        v_exposicion := NEW.monto_total;
    ELSE
        SELECT COALESCE(
            CASE
                WHEN COUNT(*) > 0
                THEN COALESCE(
                    SUM(amortizacion)
                    FILTER (
                        WHERE estado_pago
                        IN ('PENDIENTE', 'VENCIDA')
                    ), 0
                )
            END,
            NEW.capital_capitalizado,
            NEW.monto_total
        )
        INTO v_exposicion
        FROM plan_pago_cuota
        WHERE id_compra = NEW.id_compra;
    END IF;

    v_credito_disponible :=
        v_limite_credito - v_credito_utilizado;

    IF v_exposicion > v_credito_disponible THEN
        RAISE EXCEPTION
            'Crédito insuficiente. Disponible: %, solicitado: %.',
            v_credito_disponible,
            v_exposicion;
    END IF;

    RETURN NEW;
END;
$$;


ALTER FUNCTION public.fn_validar_limite_credito() OWNER TO postgres;

--
-- TOC entry 269 (class 1255 OID 123381)
-- Name: fn_validar_pago_completo(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_validar_pago_completo() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_total_a_pagar NUMERIC(14,2);
    v_id_cliente INTEGER;
    v_id_tienda INTEGER;
BEGIN

    -- =========================================================
    -- 1. VERIFICAR ESTADO DE CUENTA
    -- =========================================================
    SELECT
        ec.id_cliente,
        ec.id_tienda
    INTO
        v_id_cliente,
        v_id_tienda
    FROM estado_cuenta ec
    WHERE ec.id_estado_cuenta = NEW.id_estado_cuenta;

    IF NOT FOUND THEN
        RAISE EXCEPTION
            'El estado de cuenta % no existe.',
            NEW.id_estado_cuenta;
    END IF;


    -- =========================================================
    -- 2. VALIDAR CLIENTE
    -- =========================================================
    IF NEW.id_cliente <> v_id_cliente THEN
        RAISE EXCEPTION
            'El cliente del pago no corresponde al estado de cuenta.';
    END IF;


    -- =========================================================
    -- 3. VALIDAR TIENDA
    -- =========================================================
    IF NEW.id_tienda <> v_id_tienda THEN
        RAISE EXCEPTION
            'La tienda del pago no corresponde al estado de cuenta.';
    END IF;


    -- =========================================================
    -- 4. CALCULAR TOTAL REAL A PAGAR
    --    incluyendo mora si existe atraso
    -- =========================================================
    v_total_a_pagar :=
        fn_total_exigible_pago(
            NEW.id_estado_cuenta,
            NEW.fecha_pago_real
        );


    -- =========================================================
    -- 5. IMPEDIR PAGOS PARCIALES Y SOBREPAGOS
    -- =========================================================
    IF NEW.monto_pagado <> v_total_a_pagar THEN

        RAISE EXCEPTION
            'Pago rechazado. El total a pagar es %. Monto recibido: %.',
            v_total_a_pagar,
            NEW.monto_pagado;

    END IF;


    RETURN NEW;

END;
$$;


ALTER FUNCTION public.fn_validar_pago_completo() OWNER TO postgres;

--
-- TOC entry 252 (class 1255 OID 123386)
-- Name: fn_validar_plazo_maximo(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_validar_plazo_maximo() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_plazo_maximo SMALLINT;
BEGIN

    -- Solo aplica a compras financiadas en cuotas
    IF NEW.modalidad_pago = 'CUOTAS' THEN

        SELECT c.plazo_maximo_meses
        INTO v_plazo_maximo
        FROM cliente_credito c
        WHERE c.id_cliente = NEW.id_cliente
          AND c.id_tienda = NEW.id_tienda
          AND c.estado = TRUE;

        IF NOT FOUND THEN
            RAISE EXCEPTION
                'Compra rechazada. El cliente no existe, está inactivo o no pertenece a la tienda.';
        END IF;

        IF NEW.numero_cuotas > v_plazo_maximo THEN
            RAISE EXCEPTION
                'Compra rechazada. El cliente admite como máximo % cuotas. Se solicitaron %.',
                v_plazo_maximo,
                NEW.numero_cuotas;
        END IF;

    END IF;

    RETURN NEW;
END;
$$;


ALTER FUNCTION public.fn_validar_plazo_maximo() OWNER TO postgres;

--
-- TOC entry 257 (class 1255 OID 139384)
-- Name: sp_extornar_pago(integer, character varying); Type: PROCEDURE; Schema: public; Owner: postgres
--

CREATE PROCEDURE public.sp_extornar_pago(IN p_id_pago integer, IN p_motivo character varying)
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_existe BOOLEAN;
BEGIN
    SELECT EXISTS(SELECT 1 FROM pago WHERE id_pago = p_id_pago) INTO v_existe;

    IF NOT v_existe THEN
        RAISE EXCEPTION 'El pago % no existe o ya fue extornado.', p_id_pago;
    END IF;

    -- La magia de la v3: al hacer DELETE en 'pago', PostgreSQL elimina en cascada 'detalle_pago_prelacion'
    -- y los triggers recalcularán automáticamente el estado de la cuota, la compra y el estado de cuenta
    -- devolviéndolos a 'PENDIENTE' o 'VENCIDO' según corresponda.
    DELETE FROM pago WHERE id_pago = p_id_pago;

    RAISE NOTICE 'El pago % fue extornado exitosamente. Motivo auditado: %', p_id_pago, p_motivo;
END;
$$;


ALTER PROCEDURE public.sp_extornar_pago(IN p_id_pago integer, IN p_motivo character varying) OWNER TO postgres;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 251 (class 1259 OID 139366)
-- Name: auditoria_financiera; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.auditoria_financiera (
    id_auditoria integer NOT NULL,
    tabla_afectada character varying(50) NOT NULL,
    accion character varying(20) NOT NULL,
    registro_id integer NOT NULL,
    detalle_previo text,
    detalle_nuevo text,
    usuario_db character varying(50) DEFAULT CURRENT_USER,
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);


ALTER TABLE public.auditoria_financiera OWNER TO postgres;

--
-- TOC entry 250 (class 1259 OID 139365)
-- Name: auditoria_financiera_id_auditoria_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.auditoria_financiera ALTER COLUMN id_auditoria ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.auditoria_financiera_id_auditoria_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 228 (class 1259 OID 123071)
-- Name: cliente_credito; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.cliente_credito (
    id_cliente integer NOT NULL,
    id_tienda integer NOT NULL,
    id_usuario integer,
    dni character varying(8) NOT NULL,
    nombres character varying(100) NOT NULL,
    apellidos character varying(100) NOT NULL,
    telefono character varying(20),
    direccion character varying(200),
    moneda character varying(3) DEFAULT 'PEN'::character varying NOT NULL,
    limite_credito numeric(12,2) NOT NULL,
    tipo_tasa character varying(10) DEFAULT 'EFECTIVA'::character varying NOT NULL,
    tasa_interes numeric(12,9) NOT NULL,
    periodo_tasa character varying(15) DEFAULT 'ANUAL'::character varying NOT NULL,
    capitalizacion_tasa character varying(15),
    tipo_tasa_mora character varying(10) DEFAULT 'EFECTIVA'::character varying NOT NULL,
    tasa_mora numeric(12,9) DEFAULT 0 NOT NULL,
    periodo_tasa_mora character varying(15) DEFAULT 'ANUAL'::character varying NOT NULL,
    capitalizacion_mora character varying(15),
    dia_corte smallint NOT NULL,
    hora_corte time without time zone DEFAULT '23:59:59'::time without time zone NOT NULL,
    dia_pago smallint NOT NULL,
    plazo_maximo_meses smallint NOT NULL,
    estado boolean DEFAULT true NOT NULL,
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_cliente_capitalizacion CHECK (((((tipo_tasa)::text = 'EFECTIVA'::text) AND (capitalizacion_tasa IS NULL)) OR (((tipo_tasa)::text = 'NOMINAL'::text) AND (capitalizacion_tasa IS NOT NULL) AND ((capitalizacion_tasa)::text = ANY ((ARRAY['SEMESTRAL'::character varying, 'TRIMESTRAL'::character varying, 'BIMESTRAL'::character varying, 'MENSUAL'::character varying, 'QUINCENAL'::character varying, 'DIARIA'::character varying])::text[]))))),
    CONSTRAINT ck_cliente_capitalizacion_mora CHECK (((tasa_mora = (0)::numeric) OR (((tipo_tasa_mora)::text = 'EFECTIVA'::text) AND (capitalizacion_mora IS NULL)) OR (((tipo_tasa_mora)::text = 'NOMINAL'::text) AND (capitalizacion_mora IS NOT NULL) AND ((capitalizacion_mora)::text = ANY ((ARRAY['SEMESTRAL'::character varying, 'TRIMESTRAL'::character varying, 'BIMESTRAL'::character varying, 'MENSUAL'::character varying, 'QUINCENAL'::character varying, 'DIARIA'::character varying])::text[]))))),
    CONSTRAINT ck_cliente_dia_corte CHECK (((dia_corte >= 1) AND (dia_corte <= 28))),
    CONSTRAINT ck_cliente_dia_pago CHECK (((dia_pago >= 1) AND (dia_pago <= 28))),
    CONSTRAINT ck_cliente_dni CHECK (((dni)::text ~ '^[0-9]{8}$'::text)),
    CONSTRAINT ck_cliente_limite CHECK ((limite_credito > (0)::numeric)),
    CONSTRAINT ck_cliente_moneda CHECK (((moneda)::text = ANY ((ARRAY['PEN'::character varying, 'USD'::character varying])::text[]))),
    CONSTRAINT ck_cliente_periodo_tasa CHECK (((periodo_tasa)::text = ANY ((ARRAY['ANUAL'::character varying, 'SEMESTRAL'::character varying, 'TRIMESTRAL'::character varying, 'BIMESTRAL'::character varying, 'MENSUAL'::character varying, 'QUINCENAL'::character varying, 'DIARIA'::character varying])::text[]))),
    CONSTRAINT ck_cliente_periodo_tasa_mora CHECK (((periodo_tasa_mora)::text = ANY ((ARRAY['ANUAL'::character varying, 'SEMESTRAL'::character varying, 'TRIMESTRAL'::character varying, 'BIMESTRAL'::character varying, 'MENSUAL'::character varying, 'QUINCENAL'::character varying, 'DIARIA'::character varying])::text[]))),
    CONSTRAINT ck_cliente_plazo CHECK ((plazo_maximo_meses >= 1)),
    CONSTRAINT ck_cliente_tasa CHECK ((tasa_interes > (0)::numeric)),
    CONSTRAINT ck_cliente_tasa_mora CHECK ((tasa_mora >= (0)::numeric)),
    CONSTRAINT ck_cliente_tipo_tasa CHECK (((tipo_tasa)::text = ANY ((ARRAY['NOMINAL'::character varying, 'EFECTIVA'::character varying])::text[]))),
    CONSTRAINT ck_cliente_tipo_tasa_mora CHECK (((tipo_tasa_mora)::text = ANY ((ARRAY['NOMINAL'::character varying, 'EFECTIVA'::character varying])::text[])))
);


ALTER TABLE public.cliente_credito OWNER TO postgres;

--
-- TOC entry 227 (class 1259 OID 123070)
-- Name: cliente_credito_id_cliente_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.cliente_credito ALTER COLUMN id_cliente ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.cliente_credito_id_cliente_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 230 (class 1259 OID 123135)
-- Name: compra_credito; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.compra_credito (
    id_compra integer NOT NULL,
    id_cliente integer NOT NULL,
    id_tienda integer NOT NULL,
    fecha_compra timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    modalidad_pago character varying(15) NOT NULL,
    numero_cuotas smallint DEFAULT 1 NOT NULL,
    monto_total numeric(12,2) NOT NULL,
    fecha_corte_aplicable date NOT NULL,
    fecha_pago_correspondiente date NOT NULL,
    dias_gracia integer DEFAULT 0 NOT NULL,
    capital_capitalizado numeric(12,2),
    moneda_aplicada character varying(3) NOT NULL,
    tipo_tasa_aplicada character varying(10) NOT NULL,
    tasa_aplicada numeric(12,9) NOT NULL,
    periodo_tasa_aplicada character varying(15) NOT NULL,
    capitalizacion_tasa_aplicada character varying(15),
    tipo_tasa_mora_aplicada character varying(10) NOT NULL,
    tasa_mora_aplicada numeric(12,9) NOT NULL,
    periodo_tasa_mora_aplicada character varying(15) NOT NULL,
    capitalizacion_mora_aplicada character varying(15),
    estado character varying(15) DEFAULT 'VIGENTE'::character varying NOT NULL,
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_compra_capital_capitalizado CHECK (((capital_capitalizado IS NULL) OR (capital_capitalizado > (0)::numeric))),
    CONSTRAINT ck_compra_capitalizacion CHECK (((((tipo_tasa_aplicada)::text = 'EFECTIVA'::text) AND (capitalizacion_tasa_aplicada IS NULL)) OR (((tipo_tasa_aplicada)::text = 'NOMINAL'::text) AND (capitalizacion_tasa_aplicada IS NOT NULL) AND ((capitalizacion_tasa_aplicada)::text = ANY ((ARRAY['SEMESTRAL'::character varying, 'TRIMESTRAL'::character varying, 'BIMESTRAL'::character varying, 'MENSUAL'::character varying, 'QUINCENAL'::character varying, 'DIARIA'::character varying])::text[]))))),
    CONSTRAINT ck_compra_capitalizacion_mora CHECK (((tasa_mora_aplicada = (0)::numeric) OR (((tipo_tasa_mora_aplicada)::text = 'EFECTIVA'::text) AND (capitalizacion_mora_aplicada IS NULL)) OR (((tipo_tasa_mora_aplicada)::text = 'NOMINAL'::text) AND (capitalizacion_mora_aplicada IS NOT NULL) AND ((capitalizacion_mora_aplicada)::text = ANY ((ARRAY['SEMESTRAL'::character varying, 'TRIMESTRAL'::character varying, 'BIMESTRAL'::character varying, 'MENSUAL'::character varying, 'QUINCENAL'::character varying, 'DIARIA'::character varying])::text[]))))),
    CONSTRAINT ck_compra_estado CHECK (((estado)::text = ANY ((ARRAY['VIGENTE'::character varying, 'PAGADA'::character varying, 'VENCIDA'::character varying, 'ANULADA'::character varying])::text[]))),
    CONSTRAINT ck_compra_gracia CHECK ((dias_gracia >= 0)),
    CONSTRAINT ck_compra_modalidad CHECK (((modalidad_pago)::text = ANY ((ARRAY['FIN_DE_MES'::character varying, 'CUOTAS'::character varying])::text[]))),
    CONSTRAINT ck_compra_moneda CHECK (((moneda_aplicada)::text = ANY ((ARRAY['PEN'::character varying, 'USD'::character varying])::text[]))),
    CONSTRAINT ck_compra_monto CHECK ((monto_total > (0)::numeric)),
    CONSTRAINT ck_compra_numero_cuotas CHECK (((((modalidad_pago)::text = 'FIN_DE_MES'::text) AND (numero_cuotas = 1)) OR (((modalidad_pago)::text = 'CUOTAS'::text) AND (numero_cuotas >= 2)))),
    CONSTRAINT ck_compra_tasa CHECK ((tasa_aplicada > (0)::numeric)),
    CONSTRAINT ck_compra_tasa_mora CHECK ((tasa_mora_aplicada >= (0)::numeric)),
    CONSTRAINT ck_compra_tipo_tasa CHECK (((tipo_tasa_aplicada)::text = ANY ((ARRAY['NOMINAL'::character varying, 'EFECTIVA'::character varying])::text[]))),
    CONSTRAINT ck_compra_tipo_tasa_mora CHECK (((tipo_tasa_mora_aplicada)::text = ANY ((ARRAY['NOMINAL'::character varying, 'EFECTIVA'::character varying])::text[])))
);


ALTER TABLE public.compra_credito OWNER TO postgres;

--
-- TOC entry 229 (class 1259 OID 123134)
-- Name: compra_credito_id_compra_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.compra_credito ALTER COLUMN id_compra ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.compra_credito_id_compra_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 232 (class 1259 OID 123183)
-- Name: detalle_compra; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.detalle_compra (
    id_detalle integer NOT NULL,
    id_compra integer NOT NULL,
    id_tienda integer NOT NULL,
    id_producto integer NOT NULL,
    cantidad numeric(10,2) NOT NULL,
    precio_unitario numeric(12,2) NOT NULL,
    subtotal numeric(12,2) NOT NULL,
    CONSTRAINT ck_detalle_cantidad CHECK ((cantidad > (0)::numeric)),
    CONSTRAINT ck_detalle_cantidad_entera CHECK ((cantidad = trunc(cantidad))),
    CONSTRAINT ck_detalle_precio CHECK ((precio_unitario > (0)::numeric)),
    CONSTRAINT ck_detalle_subtotal CHECK ((subtotal > (0)::numeric)),
    CONSTRAINT ck_subtotal_correcto CHECK ((subtotal = round((cantidad * precio_unitario), 2)))
);


ALTER TABLE public.detalle_compra OWNER TO postgres;

--
-- TOC entry 231 (class 1259 OID 123182)
-- Name: detalle_compra_id_detalle_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.detalle_compra ALTER COLUMN id_detalle ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.detalle_compra_id_detalle_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 238 (class 1259 OID 123272)
-- Name: detalle_estado_cuenta; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.detalle_estado_cuenta (
    id_detalle_estado integer NOT NULL,
    id_estado_cuenta integer NOT NULL,
    id_compra integer NOT NULL,
    id_cuota integer,
    capital_exigible numeric(12,2) DEFAULT 0 NOT NULL,
    interes_compensatorio numeric(12,2) DEFAULT 0 NOT NULL,
    total_linea numeric(12,2) NOT NULL,
    CONSTRAINT ck_detalle_estado_capital CHECK ((capital_exigible >= (0)::numeric)),
    CONSTRAINT ck_detalle_estado_interes CHECK ((interes_compensatorio >= (0)::numeric)),
    CONSTRAINT ck_detalle_estado_total CHECK ((total_linea >= (0)::numeric)),
    CONSTRAINT ck_detalle_total_correcto CHECK ((total_linea = (capital_exigible + interes_compensatorio)))
);


ALTER TABLE public.detalle_estado_cuenta OWNER TO postgres;

--
-- TOC entry 237 (class 1259 OID 123271)
-- Name: detalle_estado_cuenta_id_detalle_estado_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.detalle_estado_cuenta ALTER COLUMN id_detalle_estado ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.detalle_estado_cuenta_id_detalle_estado_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 242 (class 1259 OID 123327)
-- Name: detalle_pago_prelacion; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.detalle_pago_prelacion (
    id_detalle_pago integer NOT NULL,
    id_pago integer NOT NULL,
    id_compra integer NOT NULL,
    id_cuota integer,
    monto_mora numeric(12,2) DEFAULT 0 NOT NULL,
    monto_compensatorio numeric(12,2) DEFAULT 0 NOT NULL,
    monto_capital numeric(12,2) DEFAULT 0 NOT NULL,
    CONSTRAINT ck_detalle_pago_monto CHECK ((((monto_mora + monto_compensatorio) + monto_capital) > (0)::numeric)),
    CONSTRAINT ck_pago_capital CHECK ((monto_capital >= (0)::numeric)),
    CONSTRAINT ck_pago_compensatorio CHECK ((monto_compensatorio >= (0)::numeric)),
    CONSTRAINT ck_pago_mora CHECK ((monto_mora >= (0)::numeric))
);


ALTER TABLE public.detalle_pago_prelacion OWNER TO postgres;

--
-- TOC entry 5255 (class 0 OID 0)
-- Dependencies: 242
-- Name: TABLE detalle_pago_prelacion; Type: COMMENT; Schema: public; Owner: postgres
--

COMMENT ON TABLE public.detalle_pago_prelacion IS 'Distribución del pago: interés moratorio, interés compensatorio y capital.';


--
-- TOC entry 241 (class 1259 OID 123326)
-- Name: detalle_pago_prelacion_id_detalle_pago_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.detalle_pago_prelacion ALTER COLUMN id_detalle_pago ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.detalle_pago_prelacion_id_detalle_pago_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 236 (class 1259 OID 123240)
-- Name: estado_cuenta; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.estado_cuenta (
    id_estado_cuenta integer NOT NULL,
    id_cliente integer NOT NULL,
    id_tienda integer NOT NULL,
    fecha_corte date NOT NULL,
    fecha_pago date NOT NULL,
    total_capital numeric(12,2) DEFAULT 0 NOT NULL,
    total_interes_compensatorio numeric(12,2) DEFAULT 0 NOT NULL,
    total_exigible numeric(12,2) DEFAULT 0 NOT NULL,
    estado character varying(15) DEFAULT 'PENDIENTE'::character varying NOT NULL,
    fecha_generacion timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_estado_capital CHECK ((total_capital >= (0)::numeric)),
    CONSTRAINT ck_estado_cuenta_estado CHECK (((estado)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'PAGADO'::character varying, 'VENCIDO'::character varying])::text[]))),
    CONSTRAINT ck_estado_interes CHECK ((total_interes_compensatorio >= (0)::numeric)),
    CONSTRAINT ck_estado_total CHECK ((total_exigible >= (0)::numeric)),
    CONSTRAINT ck_estado_total_correcto CHECK ((total_exigible = (total_capital + total_interes_compensatorio)))
);


ALTER TABLE public.estado_cuenta OWNER TO postgres;

--
-- TOC entry 235 (class 1259 OID 123239)
-- Name: estado_cuenta_id_estado_cuenta_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.estado_cuenta ALTER COLUMN id_estado_cuenta ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.estado_cuenta_id_estado_cuenta_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 240 (class 1259 OID 123304)
-- Name: pago; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.pago (
    id_pago integer NOT NULL,
    id_cliente integer NOT NULL,
    id_tienda integer NOT NULL,
    fecha_pago_real timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    monto_pagado numeric(12,2) NOT NULL,
    medio_pago character varying(20) DEFAULT 'EFECTIVO'::character varying NOT NULL,
    comprobante character varying(50),
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    id_estado_cuenta integer NOT NULL,
    CONSTRAINT ck_pago_medio CHECK (((medio_pago)::text = ANY ((ARRAY['EFECTIVO'::character varying, 'YAPE'::character varying, 'PLIN'::character varying, 'TRANSFERENCIA'::character varying, 'TARJETA'::character varying])::text[]))),
    CONSTRAINT ck_pago_monto CHECK ((monto_pagado > (0)::numeric))
);


ALTER TABLE public.pago OWNER TO postgres;

--
-- TOC entry 239 (class 1259 OID 123303)
-- Name: pago_id_pago_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.pago ALTER COLUMN id_pago ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.pago_id_pago_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 234 (class 1259 OID 123209)
-- Name: plan_pago_cuota; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.plan_pago_cuota (
    id_cuota integer NOT NULL,
    id_compra integer NOT NULL,
    numero_cuota smallint NOT NULL,
    fecha_vencimiento date NOT NULL,
    saldo_inicial numeric(12,2) NOT NULL,
    cuota_fija numeric(12,2) NOT NULL,
    interes numeric(12,2) NOT NULL,
    amortizacion numeric(12,2) NOT NULL,
    saldo_insoluto numeric(12,2) NOT NULL,
    estado_pago character varying(15) DEFAULT 'PENDIENTE'::character varying NOT NULL,
    CONSTRAINT ck_cuota_amortizacion CHECK ((amortizacion >= (0)::numeric)),
    CONSTRAINT ck_cuota_composicion CHECK ((cuota_fija = (interes + amortizacion))),
    CONSTRAINT ck_cuota_estado CHECK (((estado_pago)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'VENCIDA'::character varying, 'PAGADA'::character varying])::text[]))),
    CONSTRAINT ck_cuota_fija CHECK ((cuota_fija > (0)::numeric)),
    CONSTRAINT ck_cuota_interes CHECK ((interes >= (0)::numeric)),
    CONSTRAINT ck_cuota_numero CHECK ((numero_cuota >= 1)),
    CONSTRAINT ck_cuota_saldo CHECK ((saldo_insoluto >= (0)::numeric)),
    CONSTRAINT ck_cuota_saldo_correcto CHECK ((saldo_insoluto = (saldo_inicial - amortizacion))),
    CONSTRAINT ck_cuota_saldo_inicial CHECK ((saldo_inicial >= (0)::numeric))
);


ALTER TABLE public.plan_pago_cuota OWNER TO postgres;

--
-- TOC entry 5256 (class 0 OID 0)
-- Dependencies: 234
-- Name: TABLE plan_pago_cuota; Type: COMMENT; Schema: public; Owner: postgres
--

COMMENT ON TABLE public.plan_pago_cuota IS 'Cronograma de pagos mediante Método Francés Vencido Simple Ordinario con mes comercial de 30 días.';


--
-- TOC entry 233 (class 1259 OID 123208)
-- Name: plan_pago_cuota_id_cuota_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.plan_pago_cuota ALTER COLUMN id_cuota ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.plan_pago_cuota_id_cuota_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 226 (class 1259 OID 123030)
-- Name: producto; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.producto (
    id_producto integer NOT NULL,
    id_tienda integer NOT NULL,
    codigo character varying(30) NOT NULL,
    nombre character varying(100) NOT NULL,
    proveedor character varying(150),
    marca character varying(50),
    descripcion character varying(255) NOT NULL,
    unidad_medida character varying(20) DEFAULT 'UNIDAD'::character varying NOT NULL,
    imagen_url character varying(500),
    precio_contado numeric(12,2) NOT NULL,
    precio_credito numeric(12,2) NOT NULL,
    permite_fin_mes boolean DEFAULT true NOT NULL,
    permite_cuotas boolean DEFAULT true NOT NULL,
    estado boolean DEFAULT true NOT NULL,
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_producto_codigo CHECK ((btrim((codigo)::text) <> ''::text)),
    CONSTRAINT ck_producto_descripcion CHECK ((btrim((descripcion)::text) <> ''::text)),
    CONSTRAINT ck_producto_modalidad CHECK ((permite_fin_mes OR permite_cuotas)),
    CONSTRAINT ck_producto_nombre CHECK ((btrim((nombre)::text) <> ''::text)),
    CONSTRAINT ck_producto_precio_contado CHECK ((precio_contado > (0)::numeric)),
    CONSTRAINT ck_producto_precio_credito CHECK ((precio_credito > (0)::numeric)),
    CONSTRAINT ck_producto_unidad CHECK ((btrim((unidad_medida)::text) <> ''::text))
);


ALTER TABLE public.producto OWNER TO postgres;

--
-- TOC entry 225 (class 1259 OID 123029)
-- Name: producto_id_producto_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.producto ALTER COLUMN id_producto ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.producto_id_producto_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 220 (class 1259 OID 122958)
-- Name: rol; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.rol (
    id_rol integer NOT NULL,
    nombre character varying(30) NOT NULL,
    descripcion character varying(150),
    CONSTRAINT ck_rol_nombre CHECK (((nombre)::text = ANY ((ARRAY['ADMIN_SISTEMA'::character varying, 'ADMIN_TIENDA'::character varying, 'CLIENTE'::character varying])::text[])))
);


ALTER TABLE public.rol OWNER TO postgres;

--
-- TOC entry 219 (class 1259 OID 122957)
-- Name: rol_id_rol_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.rol ALTER COLUMN id_rol ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.rol_id_rol_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 224 (class 1259 OID 122999)
-- Name: tienda; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.tienda (
    id_tienda integer NOT NULL,
    ruc character varying(11) NOT NULL,
    razon_social character varying(150) NOT NULL,
    nombre_comercial character varying(100) NOT NULL,
    giro_negocio character varying(50) NOT NULL,
    direccion character varying(200) NOT NULL,
    telefono character varying(20),
    id_usuario_admin integer NOT NULL,
    estado boolean DEFAULT true NOT NULL,
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_tienda_direccion CHECK ((btrim((direccion)::text) <> ''::text)),
    CONSTRAINT ck_tienda_giro CHECK ((btrim((giro_negocio)::text) <> ''::text)),
    CONSTRAINT ck_tienda_nombre_comercial CHECK ((btrim((nombre_comercial)::text) <> ''::text)),
    CONSTRAINT ck_tienda_razon_social CHECK ((btrim((razon_social)::text) <> ''::text)),
    CONSTRAINT ck_tienda_ruc CHECK (((ruc)::text ~ '^[0-9]{11}$'::text))
);


ALTER TABLE public.tienda OWNER TO postgres;

--
-- TOC entry 223 (class 1259 OID 122998)
-- Name: tienda_id_tienda_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.tienda ALTER COLUMN id_tienda ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.tienda_id_tienda_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 249 (class 1259 OID 139346)
-- Name: tipo_cambio; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.tipo_cambio (
    id_tipo_cambio integer NOT NULL,
    fecha date NOT NULL,
    moneda_origen character varying(3) DEFAULT 'USD'::character varying NOT NULL,
    moneda_destino character varying(3) DEFAULT 'PEN'::character varying NOT NULL,
    factor_compra numeric(10,4) NOT NULL,
    factor_venta numeric(10,4) NOT NULL,
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_tipo_cambio_compra CHECK ((factor_compra > (0)::numeric)),
    CONSTRAINT ck_tipo_cambio_venta CHECK ((factor_venta > (0)::numeric))
);


ALTER TABLE public.tipo_cambio OWNER TO postgres;

--
-- TOC entry 5257 (class 0 OID 0)
-- Dependencies: 249
-- Name: TABLE tipo_cambio; Type: COMMENT; Schema: public; Owner: postgres
--

COMMENT ON TABLE public.tipo_cambio IS 'Cotización diaria para unificar reportes de tiendas que operan en Soles y Dólares.';


--
-- TOC entry 248 (class 1259 OID 139345)
-- Name: tipo_cambio_id_tipo_cambio_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.tipo_cambio ALTER COLUMN id_tipo_cambio ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.tipo_cambio_id_tipo_cambio_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 222 (class 1259 OID 122969)
-- Name: usuario; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.usuario (
    id_usuario integer NOT NULL,
    username character varying(50) NOT NULL,
    password_hash character varying(255) NOT NULL,
    email character varying(100) NOT NULL,
    nombres_completos character varying(150) NOT NULL,
    id_rol integer NOT NULL,
    estado boolean DEFAULT true NOT NULL,
    fecha_creacion timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_usuario_email CHECK ((btrim((email)::text) <> ''::text)),
    CONSTRAINT ck_usuario_nombre CHECK ((btrim((nombres_completos)::text) <> ''::text)),
    CONSTRAINT ck_usuario_username CHECK ((btrim((username)::text) <> ''::text))
);


ALTER TABLE public.usuario OWNER TO postgres;

--
-- TOC entry 221 (class 1259 OID 122968)
-- Name: usuario_id_usuario_seq; Type: SEQUENCE; Schema: public; Owner: postgres
--

ALTER TABLE public.usuario ALTER COLUMN id_usuario ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.usuario_id_usuario_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 247 (class 1259 OID 139340)
-- Name: vw_cierre_caja_diario; Type: VIEW; Schema: public; Owner: postgres
--

CREATE VIEW public.vw_cierre_caja_diario AS
 SELECT p.id_tienda,
    t.nombre_comercial,
    (p.fecha_pago_real)::date AS fecha_cierre,
    p.medio_pago,
    count(p.id_pago) AS cantidad_operaciones,
    sum(p.monto_pagado) AS total_ingresado
   FROM (public.pago p
     JOIN public.tienda t ON ((p.id_tienda = t.id_tienda)))
  GROUP BY p.id_tienda, t.nombre_comercial, ((p.fecha_pago_real)::date), p.medio_pago
  ORDER BY ((p.fecha_pago_real)::date) DESC, p.id_tienda, (sum(p.monto_pagado)) DESC;


ALTER VIEW public.vw_cierre_caja_diario OWNER TO postgres;

--
-- TOC entry 5258 (class 0 OID 0)
-- Dependencies: 247
-- Name: VIEW vw_cierre_caja_diario; Type: COMMENT; Schema: public; Owner: postgres
--

COMMENT ON VIEW public.vw_cierre_caja_diario IS 'Agrupa los ingresos diarios por tienda y medio de pago para el cuadre de caja del administrador.';


--
-- TOC entry 243 (class 1259 OID 123388)
-- Name: vw_credito_disponible; Type: VIEW; Schema: public; Owner: postgres
--

CREATE VIEW public.vw_credito_disponible AS
 SELECT c.id_cliente,
    c.id_tienda,
    c.dni,
    c.nombres,
    c.apellidos,
    c.moneda,
    c.limite_credito,
    (COALESCE(sum(
        CASE
            WHEN ((cc.modalidad_pago)::text = 'FIN_DE_MES'::text) THEN cc.monto_total
            WHEN ((cc.modalidad_pago)::text = 'CUOTAS'::text) THEN
            CASE
                WHEN (EXISTS ( SELECT 1
                   FROM public.plan_pago_cuota pc0
                  WHERE (pc0.id_compra = cc.id_compra))) THEN COALESCE(( SELECT sum(pc.amortizacion) AS sum
                   FROM public.plan_pago_cuota pc
                  WHERE ((pc.id_compra = cc.id_compra) AND ((pc.estado_pago)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'VENCIDA'::character varying])::text[])))), (0)::numeric)
                ELSE COALESCE(cc.capital_capitalizado, cc.monto_total)
            END
            ELSE (0)::numeric
        END), (0)::numeric))::numeric(12,2) AS credito_utilizado,
    ((c.limite_credito - COALESCE(sum(
        CASE
            WHEN ((cc.modalidad_pago)::text = 'FIN_DE_MES'::text) THEN cc.monto_total
            WHEN ((cc.modalidad_pago)::text = 'CUOTAS'::text) THEN
            CASE
                WHEN (EXISTS ( SELECT 1
                   FROM public.plan_pago_cuota pc0
                  WHERE (pc0.id_compra = cc.id_compra))) THEN COALESCE(( SELECT sum(pc.amortizacion) AS sum
                   FROM public.plan_pago_cuota pc
                  WHERE ((pc.id_compra = cc.id_compra) AND ((pc.estado_pago)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'VENCIDA'::character varying])::text[])))), (0)::numeric)
                ELSE COALESCE(cc.capital_capitalizado, cc.monto_total)
            END
            ELSE (0)::numeric
        END), (0)::numeric)))::numeric(12,2) AS credito_disponible
   FROM (public.cliente_credito c
     LEFT JOIN public.compra_credito cc ON (((cc.id_cliente = c.id_cliente) AND (cc.id_tienda = c.id_tienda) AND ((cc.estado)::text = ANY ((ARRAY['VIGENTE'::character varying, 'VENCIDA'::character varying])::text[])))))
  GROUP BY c.id_cliente, c.id_tienda, c.dni, c.nombres, c.apellidos, c.moneda, c.limite_credito;


ALTER VIEW public.vw_credito_disponible OWNER TO postgres;

--
-- TOC entry 244 (class 1259 OID 123393)
-- Name: vw_cuotas_pendientes; Type: VIEW; Schema: public; Owner: postgres
--

CREATE VIEW public.vw_cuotas_pendientes AS
 SELECT pc.id_cuota,
    pc.id_compra,
    cc.id_cliente,
    cc.id_tienda,
    c.dni,
    c.nombres,
    c.apellidos,
    pc.numero_cuota,
    pc.fecha_vencimiento,
    pc.saldo_inicial,
    pc.cuota_fija,
    pc.interes,
    pc.amortizacion,
    pc.saldo_insoluto,
    pc.estado_pago
   FROM ((public.plan_pago_cuota pc
     JOIN public.compra_credito cc ON ((pc.id_compra = cc.id_compra)))
     JOIN public.cliente_credito c ON (((cc.id_cliente = c.id_cliente) AND (cc.id_tienda = c.id_tienda))))
  WHERE (((pc.estado_pago)::text <> 'PAGADA'::text) AND (pc.fecha_vencimiento >= CURRENT_DATE));


ALTER VIEW public.vw_cuotas_pendientes OWNER TO postgres;

--
-- TOC entry 245 (class 1259 OID 123398)
-- Name: vw_cuotas_vencidas; Type: VIEW; Schema: public; Owner: postgres
--

CREATE VIEW public.vw_cuotas_vencidas AS
 SELECT pc.id_cuota,
    pc.id_compra,
    cc.id_cliente,
    cc.id_tienda,
    c.dni,
    c.nombres,
    c.apellidos,
    pc.numero_cuota,
    pc.fecha_vencimiento,
    (CURRENT_DATE - pc.fecha_vencimiento) AS dias_mora,
    pc.cuota_fija,
    pc.interes,
    pc.amortizacion,
    pc.saldo_insoluto,
    pc.estado_pago
   FROM ((public.plan_pago_cuota pc
     JOIN public.compra_credito cc ON ((pc.id_compra = cc.id_compra)))
     JOIN public.cliente_credito c ON (((cc.id_cliente = c.id_cliente) AND (cc.id_tienda = c.id_tienda))))
  WHERE (((pc.estado_pago)::text <> 'PAGADA'::text) AND (pc.fecha_vencimiento < CURRENT_DATE));


ALTER VIEW public.vw_cuotas_vencidas OWNER TO postgres;

--
-- TOC entry 246 (class 1259 OID 123403)
-- Name: vw_historial_pagos; Type: VIEW; Schema: public; Owner: postgres
--

CREATE VIEW public.vw_historial_pagos AS
 SELECT p.id_pago,
    p.id_estado_cuenta,
    p.id_cliente,
    p.id_tienda,
    c.dni,
    c.nombres,
    c.apellidos,
    p.fecha_pago_real,
    p.monto_pagado,
    p.medio_pago,
    p.comprobante,
    (COALESCE(sum(dpp.monto_mora), (0)::numeric))::numeric(12,2) AS monto_mora,
    (COALESCE(sum(dpp.monto_compensatorio), (0)::numeric))::numeric(12,2) AS monto_compensatorio,
    (COALESCE(sum(dpp.monto_capital), (0)::numeric))::numeric(12,2) AS monto_capital,
    ec.fecha_corte,
    ec.fecha_pago AS fecha_pago_programada,
    ec.estado AS estado_cuenta
   FROM (((public.pago p
     JOIN public.cliente_credito c ON (((p.id_cliente = c.id_cliente) AND (p.id_tienda = c.id_tienda))))
     JOIN public.estado_cuenta ec ON ((p.id_estado_cuenta = ec.id_estado_cuenta)))
     LEFT JOIN public.detalle_pago_prelacion dpp ON ((p.id_pago = dpp.id_pago)))
  GROUP BY p.id_pago, p.id_estado_cuenta, p.id_cliente, p.id_tienda, c.dni, c.nombres, c.apellidos, p.fecha_pago_real, p.monto_pagado, p.medio_pago, p.comprobante, ec.fecha_corte, ec.fecha_pago, ec.estado;


ALTER VIEW public.vw_historial_pagos OWNER TO postgres;

--
-- TOC entry 5249 (class 0 OID 139366)
-- Dependencies: 251
-- Data for Name: auditoria_financiera; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5231 (class 0 OID 123071)
-- Dependencies: 228
-- Data for Name: cliente_credito; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5233 (class 0 OID 123135)
-- Dependencies: 230
-- Data for Name: compra_credito; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5235 (class 0 OID 123183)
-- Dependencies: 232
-- Data for Name: detalle_compra; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5241 (class 0 OID 123272)
-- Dependencies: 238
-- Data for Name: detalle_estado_cuenta; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5245 (class 0 OID 123327)
-- Dependencies: 242
-- Data for Name: detalle_pago_prelacion; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5239 (class 0 OID 123240)
-- Dependencies: 236
-- Data for Name: estado_cuenta; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5243 (class 0 OID 123304)
-- Dependencies: 240
-- Data for Name: pago; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5237 (class 0 OID 123209)
-- Dependencies: 234
-- Data for Name: plan_pago_cuota; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5229 (class 0 OID 123030)
-- Dependencies: 226
-- Data for Name: producto; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5223 (class 0 OID 122958)
-- Dependencies: 220
-- Data for Name: rol; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5227 (class 0 OID 122999)
-- Dependencies: 224
-- Data for Name: tienda; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5247 (class 0 OID 139346)
-- Dependencies: 249
-- Data for Name: tipo_cambio; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5225 (class 0 OID 122969)
-- Dependencies: 222
-- Data for Name: usuario; Type: TABLE DATA; Schema: public; Owner: postgres
--



--
-- TOC entry 5259 (class 0 OID 0)
-- Dependencies: 250
-- Name: auditoria_financiera_id_auditoria_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5260 (class 0 OID 0)
-- Dependencies: 227
-- Name: cliente_credito_id_cliente_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5261 (class 0 OID 0)
-- Dependencies: 229
-- Name: compra_credito_id_compra_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5262 (class 0 OID 0)
-- Dependencies: 231
-- Name: detalle_compra_id_detalle_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5263 (class 0 OID 0)
-- Dependencies: 237
-- Name: detalle_estado_cuenta_id_detalle_estado_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5264 (class 0 OID 0)
-- Dependencies: 241
-- Name: detalle_pago_prelacion_id_detalle_pago_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5265 (class 0 OID 0)
-- Dependencies: 235
-- Name: estado_cuenta_id_estado_cuenta_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5266 (class 0 OID 0)
-- Dependencies: 239
-- Name: pago_id_pago_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5267 (class 0 OID 0)
-- Dependencies: 233
-- Name: plan_pago_cuota_id_cuota_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5268 (class 0 OID 0)
-- Dependencies: 225
-- Name: producto_id_producto_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5269 (class 0 OID 0)
-- Dependencies: 219
-- Name: rol_id_rol_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5270 (class 0 OID 0)
-- Dependencies: 223
-- Name: tienda_id_tienda_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5271 (class 0 OID 0)
-- Dependencies: 248
-- Name: tipo_cambio_id_tipo_cambio_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5272 (class 0 OID 0)
-- Dependencies: 221
-- Name: usuario_id_usuario_seq; Type: SEQUENCE SET; Schema: public; Owner: postgres
--



--
-- TOC entry 5037 (class 2606 OID 139379)
-- Name: auditoria_financiera auditoria_financiera_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.auditoria_financiera
    ADD CONSTRAINT auditoria_financiera_pkey PRIMARY KEY (id_auditoria);


--
-- TOC entry 4993 (class 2606 OID 123119)
-- Name: cliente_credito cliente_credito_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.cliente_credito
    ADD CONSTRAINT cliente_credito_pkey PRIMARY KEY (id_cliente);


--
-- TOC entry 5000 (class 2606 OID 123174)
-- Name: compra_credito compra_credito_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.compra_credito
    ADD CONSTRAINT compra_credito_pkey PRIMARY KEY (id_compra);


--
-- TOC entry 5006 (class 2606 OID 123197)
-- Name: detalle_compra detalle_compra_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_compra
    ADD CONSTRAINT detalle_compra_pkey PRIMARY KEY (id_detalle);


--
-- TOC entry 5021 (class 2606 OID 123287)
-- Name: detalle_estado_cuenta detalle_estado_cuenta_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_estado_cuenta
    ADD CONSTRAINT detalle_estado_cuenta_pkey PRIMARY KEY (id_detalle_estado);


--
-- TOC entry 5031 (class 2606 OID 123344)
-- Name: detalle_pago_prelacion detalle_pago_prelacion_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_pago_prelacion
    ADD CONSTRAINT detalle_pago_prelacion_pkey PRIMARY KEY (id_detalle_pago);


--
-- TOC entry 5016 (class 2606 OID 123263)
-- Name: estado_cuenta estado_cuenta_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.estado_cuenta
    ADD CONSTRAINT estado_cuenta_pkey PRIMARY KEY (id_estado_cuenta);


--
-- TOC entry 5027 (class 2606 OID 123320)
-- Name: pago pago_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.pago
    ADD CONSTRAINT pago_pkey PRIMARY KEY (id_pago);


--
-- TOC entry 5010 (class 2606 OID 123231)
-- Name: plan_pago_cuota plan_pago_cuota_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.plan_pago_cuota
    ADD CONSTRAINT plan_pago_cuota_pkey PRIMARY KEY (id_cuota);


--
-- TOC entry 4987 (class 2606 OID 123060)
-- Name: producto producto_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT producto_pkey PRIMARY KEY (id_producto);


--
-- TOC entry 4972 (class 2606 OID 122967)
-- Name: rol rol_nombre_key; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.rol
    ADD CONSTRAINT rol_nombre_key UNIQUE (nombre);


--
-- TOC entry 4974 (class 2606 OID 122965)
-- Name: rol rol_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.rol
    ADD CONSTRAINT rol_pkey PRIMARY KEY (id_rol);


--
-- TOC entry 4982 (class 2606 OID 123021)
-- Name: tienda tienda_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.tienda
    ADD CONSTRAINT tienda_pkey PRIMARY KEY (id_tienda);


--
-- TOC entry 4984 (class 2606 OID 123023)
-- Name: tienda tienda_ruc_key; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.tienda
    ADD CONSTRAINT tienda_ruc_key UNIQUE (ruc);


--
-- TOC entry 5033 (class 2606 OID 139364)
-- Name: tipo_cambio tipo_cambio_fecha_key; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.tipo_cambio
    ADD CONSTRAINT tipo_cambio_fecha_key UNIQUE (fecha);


--
-- TOC entry 5035 (class 2606 OID 139362)
-- Name: tipo_cambio tipo_cambio_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.tipo_cambio
    ADD CONSTRAINT tipo_cambio_pkey PRIMARY KEY (id_tipo_cambio);


--
-- TOC entry 4996 (class 2606 OID 123123)
-- Name: cliente_credito uq_cliente_id_tienda; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.cliente_credito
    ADD CONSTRAINT uq_cliente_id_tienda UNIQUE (id_cliente, id_tienda);


--
-- TOC entry 4998 (class 2606 OID 123121)
-- Name: cliente_credito uq_cliente_tienda_dni; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.cliente_credito
    ADD CONSTRAINT uq_cliente_tienda_dni UNIQUE (id_tienda, dni);


--
-- TOC entry 5004 (class 2606 OID 123176)
-- Name: compra_credito uq_compra_id_tienda; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.compra_credito
    ADD CONSTRAINT uq_compra_id_tienda UNIQUE (id_compra, id_tienda);


--
-- TOC entry 5012 (class 2606 OID 123233)
-- Name: plan_pago_cuota uq_compra_numero_cuota; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.plan_pago_cuota
    ADD CONSTRAINT uq_compra_numero_cuota UNIQUE (id_compra, numero_cuota);


--
-- TOC entry 5014 (class 2606 OID 131154)
-- Name: plan_pago_cuota uq_cuota_compra; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.plan_pago_cuota
    ADD CONSTRAINT uq_cuota_compra UNIQUE (id_cuota, id_compra);


--
-- TOC entry 5019 (class 2606 OID 123265)
-- Name: estado_cuenta uq_estado_cliente_corte; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.estado_cuenta
    ADD CONSTRAINT uq_estado_cliente_corte UNIQUE (id_cliente, fecha_corte);


--
-- TOC entry 5029 (class 2606 OID 123380)
-- Name: pago uq_pago_estado_cuenta; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.pago
    ADD CONSTRAINT uq_pago_estado_cuenta UNIQUE (id_estado_cuenta);


--
-- TOC entry 4989 (class 2606 OID 123064)
-- Name: producto uq_producto_id_tienda; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT uq_producto_id_tienda UNIQUE (id_producto, id_tienda);


--
-- TOC entry 4991 (class 2606 OID 123062)
-- Name: producto uq_producto_tienda_codigo; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT uq_producto_tienda_codigo UNIQUE (id_tienda, codigo);


--
-- TOC entry 4976 (class 2606 OID 122992)
-- Name: usuario usuario_email_key; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.usuario
    ADD CONSTRAINT usuario_email_key UNIQUE (email);


--
-- TOC entry 4978 (class 2606 OID 122988)
-- Name: usuario usuario_pkey; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.usuario
    ADD CONSTRAINT usuario_pkey PRIMARY KEY (id_usuario);


--
-- TOC entry 4980 (class 2606 OID 122990)
-- Name: usuario usuario_username_key; Type: CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.usuario
    ADD CONSTRAINT usuario_username_key UNIQUE (username);


--
-- TOC entry 4994 (class 1259 OID 123360)
-- Name: idx_cliente_tienda; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_cliente_tienda ON public.cliente_credito USING btree (id_tienda);


--
-- TOC entry 5001 (class 1259 OID 123362)
-- Name: idx_compra_cliente; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_compra_cliente ON public.compra_credito USING btree (id_cliente);


--
-- TOC entry 5002 (class 1259 OID 123363)
-- Name: idx_compra_tienda_fecha; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_compra_tienda_fecha ON public.compra_credito USING btree (id_tienda, fecha_compra);


--
-- TOC entry 5007 (class 1259 OID 123364)
-- Name: idx_cuota_compra; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_cuota_compra ON public.plan_pago_cuota USING btree (id_compra);


--
-- TOC entry 5008 (class 1259 OID 123365)
-- Name: idx_cuota_vencimiento; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_cuota_vencimiento ON public.plan_pago_cuota USING btree (fecha_vencimiento);


--
-- TOC entry 5017 (class 1259 OID 123366)
-- Name: idx_estado_cliente; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_estado_cliente ON public.estado_cuenta USING btree (id_cliente);


--
-- TOC entry 5024 (class 1259 OID 123367)
-- Name: idx_pago_cliente; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_pago_cliente ON public.pago USING btree (id_cliente);


--
-- TOC entry 5025 (class 1259 OID 123368)
-- Name: idx_pago_fecha; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_pago_fecha ON public.pago USING btree (fecha_pago_real);


--
-- TOC entry 4985 (class 1259 OID 123361)
-- Name: idx_producto_tienda; Type: INDEX; Schema: public; Owner: postgres
--

CREATE INDEX idx_producto_tienda ON public.producto USING btree (id_tienda);


--
-- TOC entry 5022 (class 1259 OID 131173)
-- Name: uq_estado_cuenta_cuota; Type: INDEX; Schema: public; Owner: postgres
--

CREATE UNIQUE INDEX uq_estado_cuenta_cuota ON public.detalle_estado_cuenta USING btree (id_cuota) WHERE (id_cuota IS NOT NULL);


--
-- TOC entry 5023 (class 1259 OID 131174)
-- Name: uq_estado_cuenta_fin_mes; Type: INDEX; Schema: public; Owner: postgres
--

CREATE UNIQUE INDEX uq_estado_cuenta_fin_mes ON public.detalle_estado_cuenta USING btree (id_compra) WHERE (id_cuota IS NULL);


--
-- TOC entry 5069 (class 2620 OID 123372)
-- Name: detalle_pago_prelacion trg_actualizar_estados_pago; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE TRIGGER trg_actualizar_estados_pago AFTER INSERT OR DELETE OR UPDATE ON public.detalle_pago_prelacion FOR EACH ROW EXECUTE FUNCTION public.fn_actualizar_estados_pago();


--
-- TOC entry 5067 (class 2620 OID 139383)
-- Name: pago trg_auditoria_pagos_extornados; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE TRIGGER trg_auditoria_pagos_extornados AFTER DELETE ON public.pago FOR EACH ROW EXECUTE FUNCTION public.fn_auditar_extornos_pago();


--
-- TOC entry 5058 (class 2620 OID 139381)
-- Name: cliente_credito trg_auditoria_tasas_cliente; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE TRIGGER trg_auditoria_tasas_cliente AFTER UPDATE OF tasa_interes, tasa_mora, limite_credito ON public.cliente_credito FOR EACH ROW EXECUTE FUNCTION public.fn_auditar_cambios_cliente();


--
-- TOC entry 5059 (class 2620 OID 131179)
-- Name: compra_credito trg_validar_compra_financiera; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE CONSTRAINT TRIGGER trg_validar_compra_financiera AFTER INSERT OR DELETE OR UPDATE ON public.compra_credito DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION public.fn_validar_compra_financiera();


--
-- TOC entry 5063 (class 2620 OID 131183)
-- Name: plan_pago_cuota trg_validar_cronograma_financiero; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE CONSTRAINT TRIGGER trg_validar_cronograma_financiero AFTER INSERT OR DELETE OR UPDATE ON public.plan_pago_cuota DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION public.fn_validar_compra_financiera();


--
-- TOC entry 5065 (class 2620 OID 131172)
-- Name: detalle_estado_cuenta trg_validar_detalle_estado_cuenta; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE TRIGGER trg_validar_detalle_estado_cuenta BEFORE INSERT OR UPDATE ON public.detalle_estado_cuenta FOR EACH ROW EXECUTE FUNCTION public.fn_validar_detalle_estado_cuenta();


--
-- TOC entry 5062 (class 2620 OID 131181)
-- Name: detalle_compra trg_validar_detalles_compra_financiera; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE CONSTRAINT TRIGGER trg_validar_detalles_compra_financiera AFTER INSERT OR DELETE OR UPDATE ON public.detalle_compra DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION public.fn_validar_compra_financiera();


--
-- TOC entry 5066 (class 2620 OID 131187)
-- Name: detalle_estado_cuenta trg_validar_detalles_estado_financiero; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE CONSTRAINT TRIGGER trg_validar_detalles_estado_financiero AFTER INSERT OR DELETE OR UPDATE ON public.detalle_estado_cuenta DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION public.fn_validar_estado_financiero();


--
-- TOC entry 5064 (class 2620 OID 131185)
-- Name: estado_cuenta trg_validar_estado_financiero; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE CONSTRAINT TRIGGER trg_validar_estado_financiero AFTER INSERT OR DELETE OR UPDATE ON public.estado_cuenta DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION public.fn_validar_estado_financiero();


--
-- TOC entry 5060 (class 2620 OID 131152)
-- Name: compra_credito trg_validar_limite_credito; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE TRIGGER trg_validar_limite_credito BEFORE INSERT OR UPDATE OF id_cliente, id_tienda, monto_total, modalidad_pago, capital_capitalizado, estado ON public.compra_credito FOR EACH ROW EXECUTE FUNCTION public.fn_validar_limite_credito();


--
-- TOC entry 5068 (class 2620 OID 123382)
-- Name: pago trg_validar_pago_completo; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE TRIGGER trg_validar_pago_completo BEFORE INSERT OR UPDATE ON public.pago FOR EACH ROW EXECUTE FUNCTION public.fn_validar_pago_completo();


--
-- TOC entry 5061 (class 2620 OID 123387)
-- Name: compra_credito trg_validar_plazo_maximo; Type: TRIGGER; Schema: public; Owner: postgres
--

CREATE TRIGGER trg_validar_plazo_maximo BEFORE INSERT OR UPDATE OF id_cliente, id_tienda, modalidad_pago, numero_cuotas ON public.compra_credito FOR EACH ROW EXECUTE FUNCTION public.fn_validar_plazo_maximo();


--
-- TOC entry 5041 (class 2606 OID 123124)
-- Name: cliente_credito fk_cliente_tienda; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.cliente_credito
    ADD CONSTRAINT fk_cliente_tienda FOREIGN KEY (id_tienda) REFERENCES public.tienda(id_tienda);


--
-- TOC entry 5042 (class 2606 OID 123129)
-- Name: cliente_credito fk_cliente_usuario; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.cliente_credito
    ADD CONSTRAINT fk_cliente_usuario FOREIGN KEY (id_usuario) REFERENCES public.usuario(id_usuario);


--
-- TOC entry 5043 (class 2606 OID 123177)
-- Name: compra_credito fk_compra_cliente_tienda; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.compra_credito
    ADD CONSTRAINT fk_compra_cliente_tienda FOREIGN KEY (id_cliente, id_tienda) REFERENCES public.cliente_credito(id_cliente, id_tienda);


--
-- TOC entry 5046 (class 2606 OID 123234)
-- Name: plan_pago_cuota fk_cuota_compra; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.plan_pago_cuota
    ADD CONSTRAINT fk_cuota_compra FOREIGN KEY (id_compra) REFERENCES public.compra_credito(id_compra) ON DELETE CASCADE;


--
-- TOC entry 5044 (class 2606 OID 123198)
-- Name: detalle_compra fk_detalle_compra_tienda; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_compra
    ADD CONSTRAINT fk_detalle_compra_tienda FOREIGN KEY (id_compra, id_tienda) REFERENCES public.compra_credito(id_compra, id_tienda) ON DELETE CASCADE;


--
-- TOC entry 5048 (class 2606 OID 123288)
-- Name: detalle_estado_cuenta fk_detalle_estado; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_estado_cuenta
    ADD CONSTRAINT fk_detalle_estado FOREIGN KEY (id_estado_cuenta) REFERENCES public.estado_cuenta(id_estado_cuenta) ON DELETE CASCADE;


--
-- TOC entry 5049 (class 2606 OID 123293)
-- Name: detalle_estado_cuenta fk_detalle_estado_compra; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_estado_cuenta
    ADD CONSTRAINT fk_detalle_estado_compra FOREIGN KEY (id_compra) REFERENCES public.compra_credito(id_compra);


--
-- TOC entry 5050 (class 2606 OID 123298)
-- Name: detalle_estado_cuenta fk_detalle_estado_cuota; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_estado_cuenta
    ADD CONSTRAINT fk_detalle_estado_cuota FOREIGN KEY (id_cuota) REFERENCES public.plan_pago_cuota(id_cuota);


--
-- TOC entry 5054 (class 2606 OID 123345)
-- Name: detalle_pago_prelacion fk_detalle_pago; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_pago_prelacion
    ADD CONSTRAINT fk_detalle_pago FOREIGN KEY (id_pago) REFERENCES public.pago(id_pago) ON DELETE CASCADE;


--
-- TOC entry 5055 (class 2606 OID 123350)
-- Name: detalle_pago_prelacion fk_detalle_pago_compra; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_pago_prelacion
    ADD CONSTRAINT fk_detalle_pago_compra FOREIGN KEY (id_compra) REFERENCES public.compra_credito(id_compra);


--
-- TOC entry 5056 (class 2606 OID 123355)
-- Name: detalle_pago_prelacion fk_detalle_pago_cuota; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_pago_prelacion
    ADD CONSTRAINT fk_detalle_pago_cuota FOREIGN KEY (id_cuota) REFERENCES public.plan_pago_cuota(id_cuota);


--
-- TOC entry 5045 (class 2606 OID 123203)
-- Name: detalle_compra fk_detalle_producto_tienda; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_compra
    ADD CONSTRAINT fk_detalle_producto_tienda FOREIGN KEY (id_producto, id_tienda) REFERENCES public.producto(id_producto, id_tienda);


--
-- TOC entry 5047 (class 2606 OID 123266)
-- Name: estado_cuenta fk_estado_cliente_tienda; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.estado_cuenta
    ADD CONSTRAINT fk_estado_cliente_tienda FOREIGN KEY (id_cliente, id_tienda) REFERENCES public.cliente_credito(id_cliente, id_tienda);


--
-- TOC entry 5051 (class 2606 OID 131160)
-- Name: detalle_estado_cuenta fk_estado_cuota_compra; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_estado_cuenta
    ADD CONSTRAINT fk_estado_cuota_compra FOREIGN KEY (id_cuota, id_compra) REFERENCES public.plan_pago_cuota(id_cuota, id_compra);


--
-- TOC entry 5052 (class 2606 OID 123321)
-- Name: pago fk_pago_cliente_tienda; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.pago
    ADD CONSTRAINT fk_pago_cliente_tienda FOREIGN KEY (id_cliente, id_tienda) REFERENCES public.cliente_credito(id_cliente, id_tienda);


--
-- TOC entry 5057 (class 2606 OID 131155)
-- Name: detalle_pago_prelacion fk_pago_cuota_compra; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.detalle_pago_prelacion
    ADD CONSTRAINT fk_pago_cuota_compra FOREIGN KEY (id_cuota, id_compra) REFERENCES public.plan_pago_cuota(id_cuota, id_compra);


--
-- TOC entry 5053 (class 2606 OID 123374)
-- Name: pago fk_pago_estado_cuenta; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.pago
    ADD CONSTRAINT fk_pago_estado_cuenta FOREIGN KEY (id_estado_cuenta) REFERENCES public.estado_cuenta(id_estado_cuenta);


--
-- TOC entry 5040 (class 2606 OID 123065)
-- Name: producto fk_producto_tienda; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT fk_producto_tienda FOREIGN KEY (id_tienda) REFERENCES public.tienda(id_tienda);


--
-- TOC entry 5039 (class 2606 OID 123024)
-- Name: tienda fk_tienda_admin; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.tienda
    ADD CONSTRAINT fk_tienda_admin FOREIGN KEY (id_usuario_admin) REFERENCES public.usuario(id_usuario);


--
-- TOC entry 5038 (class 2606 OID 122993)
-- Name: usuario fk_usuario_rol; Type: FK CONSTRAINT; Schema: public; Owner: postgres
--

ALTER TABLE ONLY public.usuario
    ADD CONSTRAINT fk_usuario_rol FOREIGN KEY (id_rol) REFERENCES public.rol(id_rol);


-- Completed on 2026-12-02 00:11:00

--
-- PostgreSQL database dump complete
--


-- =====================================================================
-- DATOS SEMILLA PORTABLES PARA EXPOSICIÓN (HITO 2 - MULTITIENDA)
-- Contraseñas demo (DataInitializer las convierte automáticamente a PBKDF2):
--   admin_sistema / admin123   (ADMIN_SISTEMA)
--   admin_tienda1 / admin123   (ADMIN_TIENDA - Tech Store)
--   admin_tienda2 / admin123   (ADMIN_TIENDA - Bodega El Barrio)
--   cliente1      / cliente123 (CLIENTE vinculado a ambas tiendas)
-- =====================================================================

INSERT INTO public.rol (id_rol, nombre, descripcion) OVERRIDING SYSTEM VALUE VALUES
(1, 'ADMIN_SISTEMA', 'Administrador global de la plataforma para alta y baja de tiendas'),
(2, 'ADMIN_TIENDA', 'Administrador del comercio para gestión de clientes, productos, créditos y pagos'),
(3, 'CLIENTE', 'Cliente de la tienda para consulta de cuentas corrientes y cronogramas');

INSERT INTO public.usuario (id_usuario, username, password_hash, email, nombres_completos, id_rol, estado) OVERRIDING SYSTEM VALUE VALUES
(1, 'admin_tienda1', 'HASH_PRUEBA_ADMIN123', 'admin.tienda1@techcuotas.com', 'Administrador Tech Store', 2, true),
(2, 'admin_sistema', 'HASH_PRUEBA_ADMIN123', 'admin.sistema@techcuotas.com', 'Administrador del Sistema', 1, true),
(3, 'admin_tienda2', 'HASH_PRUEBA_ADMIN123', 'admin.tienda2@techcuotas.com', 'Administrador Bodega El Barrio', 2, true),
(4, 'cliente1', 'HASH_PRUEBA_CLIENTE123', 'juan.perez@techcuotas.com', 'Juan Carlos Pérez Gómez', 3, true);

INSERT INTO public.tienda (id_tienda, ruc, razon_social, nombre_comercial, giro_negocio, direccion, telefono, id_usuario_admin, estado) OVERRIDING SYSTEM VALUE VALUES
(1, '20999999991', 'Tech Store S.A.C.', 'Tech Store', 'Tecnología', 'Av. Principal 123, Lima', '987654321', 1, true),
(2, '20999999992', 'Bodega El Barrio E.I.R.L.', 'Bodega El Barrio', 'Bodega / Abarrotes', 'Jr. Los Rosales 450, Lima', '987654322', 3, true);

INSERT INTO public.producto (id_producto, id_tienda, codigo, nombre, proveedor, marca, descripcion, unidad_medida, imagen_url, precio_contado, precio_credito, permite_fin_mes, permite_cuotas, estado) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 'PROD-001', 'Laptop Lenovo IdeaPad', 'Distribuidora Tech SAC', 'Lenovo', 'Laptop para uso académico y administrativo', 'UNIDAD', 'https://images.unsplash.com/photo-1496181133206-80ce9b88a853?w=200', 2200.00, 2450.00, true, true, true),
(2, 1, 'PROD-002', 'Monitor Samsung 24 FHD', 'Samsung Perú', 'Samsung', 'Monitor LED 24 pulgadas Full HD', 'UNIDAD', 'https://images.unsplash.com/photo-1527443224154-c4a3942d3acf?w=200', 550.00, 600.00, true, true, true),
(3, 2, 'BOD-001', 'Canasta Familiar Mensual', 'Mayorista Lima SAC', 'Varios', 'Abarrotes básicos seleccionados para el hogar', 'PAQUETE', 'https://images.unsplash.com/photo-1542838132-92c53300491e?w=200', 180.00, 200.00, true, true, true),
(4, 2, 'BOD-002', 'Saco de Arroz Extra 50kg', 'Molinos del Norte', 'Costeño', 'Arroz superior en saco de 50 kilogramos', 'BOLSA', 'https://images.unsplash.com/photo-1586201375761-83865001e31c?w=200', 165.00, 180.00, true, false, true);

INSERT INTO public.cliente_credito (id_cliente, id_tienda, id_usuario, dni, nombres, apellidos, telefono, direccion, moneda, limite_credito, tipo_tasa, tasa_interes, periodo_tasa, capitalizacion_tasa, tipo_tasa_mora, tasa_mora, periodo_tasa_mora, capitalizacion_mora, dia_corte, hora_corte, dia_pago, plazo_maximo_meses, estado) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 4, '74859632', 'Juan Carlos', 'Pérez Gómez', '999888777', 'Av. Los Olivos 456, Lima', 'PEN', 5000.00, 'EFECTIVA', 0.240000000, 'ANUAL', NULL, 'EFECTIVA', 0.120000000, 'ANUAL', NULL, 20, '23:59:59', 26, 12, true),
(2, 2, 4, '74859632', 'Juan Carlos', 'Pérez Gómez', '999888777', 'Av. Los Olivos 456, Lima', 'PEN', 1500.00, 'NOMINAL', 0.240000000, 'ANUAL', 'MENSUAL', 'EFECTIVA', 0.120000000, 'ANUAL', NULL, 20, '23:59:59', 26, 6, true);

INSERT INTO public.tipo_cambio (id_tipo_cambio, fecha, moneda_origen, moneda_destino, factor_compra, factor_venta) OVERRIDING SYSTEM VALUE VALUES
(1, '2026-11-29', 'USD', 'PEN', 3.7500, 3.7800);

-- Caso de prueba 1 (FIN_DE_MES: S/ 2,450.00, 19 días, TEA 24% -> S/ 27.97 interés, S/ 2,477.97 pagado)
BEGIN;
INSERT INTO public.compra_credito (id_compra, id_cliente, id_tienda, fecha_compra, modalidad_pago, numero_cuotas, monto_total, fecha_corte_aplicable, fecha_pago_correspondiente, dias_gracia, capital_capitalizado, moneda_aplicada, tipo_tasa_aplicada, tasa_aplicada, periodo_tasa_aplicada, capitalizacion_tasa_aplicada, tipo_tasa_mora_aplicada, tasa_mora_aplicada, periodo_tasa_mora_aplicada, capitalizacion_mora_aplicada, estado) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 1, '2026-10-07 16:30:00', 'FIN_DE_MES', 1, 2450.00, '2026-10-20', '2026-10-26', 19, NULL, 'PEN', 'EFECTIVA', 0.240000000, 'ANUAL', NULL, 'EFECTIVA', 0.120000000, 'ANUAL', NULL, 'VIGENTE');
INSERT INTO public.detalle_compra (id_detalle, id_compra, id_tienda, id_producto, cantidad, precio_unitario, subtotal) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 1, 1, 1.00, 2450.00, 2450.00);
COMMIT;

BEGIN;
INSERT INTO public.estado_cuenta (id_estado_cuenta, id_cliente, id_tienda, fecha_corte, fecha_pago, total_capital, total_interes_compensatorio, total_exigible, estado) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 1, '2026-10-20', '2026-10-26', 2450.00, 27.97, 2477.97, 'PENDIENTE');
INSERT INTO public.detalle_estado_cuenta (id_detalle_estado, id_estado_cuenta, id_compra, id_cuota, capital_exigible, interes_compensatorio, total_linea) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 1, NULL, 2450.00, 27.97, 2477.97);
COMMIT;

BEGIN;
INSERT INTO public.pago (id_pago, id_cliente, id_tienda, fecha_pago_real, monto_pagado, medio_pago, comprobante, id_estado_cuenta) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 1, '2026-10-26 10:30:00', 2477.97, 'YAPE', 'YP-20261026-001', 1);
INSERT INTO public.detalle_pago_prelacion (id_detalle_pago, id_pago, id_compra, id_cuota, monto_mora, monto_compensatorio, monto_capital) OVERRIDING SYSTEM VALUE VALUES
(1, 1, 1, NULL, 0.00, 27.97, 2450.00);
COMMIT;

-- Caso de prueba 2 (CUOTAS en Bodega El Barrio: S/ 600.00, TNA 24% cap. mensual, 11 días gracia -> S/ 604.37, 3 cuotas S/ 209.57)
BEGIN;
INSERT INTO public.compra_credito (id_compra, id_cliente, id_tienda, fecha_compra, modalidad_pago, numero_cuotas, monto_total, fecha_corte_aplicable, fecha_pago_correspondiente, dias_gracia, capital_capitalizado, moneda_aplicada, tipo_tasa_aplicada, tasa_aplicada, periodo_tasa_aplicada, capitalizacion_tasa_aplicada, tipo_tasa_mora_aplicada, tasa_mora_aplicada, periodo_tasa_mora_aplicada, capitalizacion_mora_aplicada, estado) OVERRIDING SYSTEM VALUE VALUES
(2, 2, 2, '2026-09-15 10:00:00', 'CUOTAS', 3, 600.00, '2026-09-20', '2026-09-26', 11, 604.37, 'PEN', 'NOMINAL', 0.240000000, 'ANUAL', 'MENSUAL', 'EFECTIVA', 0.120000000, 'ANUAL', NULL, 'VIGENTE');
INSERT INTO public.detalle_compra (id_detalle, id_compra, id_tienda, id_producto, cantidad, precio_unitario, subtotal) OVERRIDING SYSTEM VALUE VALUES
(2, 2, 2, 3, 3.00, 200.00, 600.00);
INSERT INTO public.plan_pago_cuota (id_cuota, id_compra, numero_cuota, fecha_vencimiento, saldo_inicial, cuota_fija, interes, amortizacion, saldo_insoluto, estado_pago) OVERRIDING SYSTEM VALUE VALUES
(1, 2, 1, '2026-10-26', 604.37, 209.57, 12.09, 197.48, 406.89, 'PENDIENTE'),
(2, 2, 2, '2026-11-26', 406.89, 209.57, 8.14, 201.43, 205.46, 'PENDIENTE'),
(3, 2, 3, '2026-12-26', 205.46, 209.57, 4.11, 205.46, 0.00, 'PENDIENTE');
COMMIT;

-- Sincronizar secuencias
SELECT pg_catalog.setval('public.rol_id_rol_seq', 3, true);
SELECT pg_catalog.setval('public.usuario_id_usuario_seq', 4, true);
SELECT pg_catalog.setval('public.tienda_id_tienda_seq', 2, true);
SELECT pg_catalog.setval('public.producto_id_producto_seq', 4, true);
SELECT pg_catalog.setval('public.cliente_credito_id_cliente_seq', 2, true);
SELECT pg_catalog.setval('public.tipo_cambio_id_tipo_cambio_seq', 1, true);
SELECT pg_catalog.setval('public.compra_credito_id_compra_seq', 2, true);
SELECT pg_catalog.setval('public.detalle_compra_id_detalle_seq', 2, true);
SELECT pg_catalog.setval('public.plan_pago_cuota_id_cuota_seq', 3, true);
SELECT pg_catalog.setval('public.estado_cuenta_id_estado_cuenta_seq', 1, true);
SELECT pg_catalog.setval('public.detalle_estado_cuenta_id_detalle_estado_seq', 1, true);
SELECT pg_catalog.setval('public.pago_id_pago_seq', 1, true);
SELECT pg_catalog.setval('public.detalle_pago_prelacion_id_detalle_pago_seq', 1, true);
