package com.dasi.presence.db;

import java.sql.Array;
import java.sql.Blob;
import java.sql.CallableStatement;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.NClob;
import java.sql.PreparedStatement;
import java.sql.SQLClientInfoException;
import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.SQLXML;
import java.sql.Savepoint;
import java.sql.Statement;
import java.sql.Struct;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Executor;

/**
 * Enveloppe simple autour d'une connexion SQLite partagée.
 * <p>
 * Sa seule particularité est que la méthode {@link #close()} ne fait rien :
 * cela permet aux DAO d'utiliser {@code try (Connection conn = ...)} sans fermer
 * prématurément une connexion en mémoire ({@code :memory:}) ou une transaction en cours.
 */
class ConnexionNonFermable implements Connection {

    private final Connection connexionReelle;

    ConnexionNonFermable(Connection connexionReelle) {
        this.connexionReelle = connexionReelle;
    }

    @Override
    public void close() throws SQLException {
        // On ne ferme pas la connexion partagée ici : elle sera fermée par DatabaseManager.close().
    }

    @Override
    public boolean isClosed() throws SQLException {
        return connexionReelle.isClosed();
    }

    @Override
    public Statement createStatement() throws SQLException {
        return connexionReelle.createStatement();
    }

    @Override
    public PreparedStatement prepareStatement(String sql) throws SQLException {
        return connexionReelle.prepareStatement(sql);
    }

    @Override
    public CallableStatement prepareCall(String sql) throws SQLException {
        return connexionReelle.prepareCall(sql);
    }

    @Override
    public String nativeSQL(String sql) throws SQLException {
        return connexionReelle.nativeSQL(sql);
    }

    @Override
    public void setAutoCommit(boolean autoCommit) throws SQLException {
        connexionReelle.setAutoCommit(autoCommit);
    }

    @Override
    public boolean getAutoCommit() throws SQLException {
        return connexionReelle.getAutoCommit();
    }

    @Override
    public void commit() throws SQLException {
        connexionReelle.commit();
    }

    @Override
    public void rollback() throws SQLException {
        connexionReelle.rollback();
    }

    @Override
    public DatabaseMetaData getMetaData() throws SQLException {
        return connexionReelle.getMetaData();
    }

    @Override
    public void setReadOnly(boolean readOnly) throws SQLException {
        connexionReelle.setReadOnly(readOnly);
    }

    @Override
    public boolean isReadOnly() throws SQLException {
        return connexionReelle.isReadOnly();
    }

    @Override
    public void setCatalog(String catalog) throws SQLException {
        connexionReelle.setCatalog(catalog);
    }

    @Override
    public String getCatalog() throws SQLException {
        return connexionReelle.getCatalog();
    }

    @Override
    public void setTransactionIsolation(int level) throws SQLException {
        connexionReelle.setTransactionIsolation(level);
    }

    @Override
    public int getTransactionIsolation() throws SQLException {
        return connexionReelle.getTransactionIsolation();
    }

    @Override
    public SQLWarning getWarnings() throws SQLException {
        return connexionReelle.getWarnings();
    }

    @Override
    public void clearWarnings() throws SQLException {
        connexionReelle.clearWarnings();
    }

    @Override
    public Statement createStatement(int resultSetType, int resultSetConcurrency) throws SQLException {
        return connexionReelle.createStatement(resultSetType, resultSetConcurrency);
    }

    @Override
    public PreparedStatement prepareStatement(String sql, int resultSetType, int resultSetConcurrency)
            throws SQLException {
        return connexionReelle.prepareStatement(sql, resultSetType, resultSetConcurrency);
    }

    @Override
    public CallableStatement prepareCall(String sql, int resultSetType, int resultSetConcurrency)
            throws SQLException {
        return connexionReelle.prepareCall(sql, resultSetType, resultSetConcurrency);
    }

    @Override
    public Map<String, Class<?>> getTypeMap() throws SQLException {
        return connexionReelle.getTypeMap();
    }

    @Override
    public void setTypeMap(Map<String, Class<?>> map) throws SQLException {
        connexionReelle.setTypeMap(map);
    }

    @Override
    public void setHoldability(int holdability) throws SQLException {
        connexionReelle.setHoldability(holdability);
    }

    @Override
    public int getHoldability() throws SQLException {
        return connexionReelle.getHoldability();
    }

    @Override
    public Savepoint setSavepoint() throws SQLException {
        return connexionReelle.setSavepoint();
    }

    @Override
    public Savepoint setSavepoint(String name) throws SQLException {
        return connexionReelle.setSavepoint(name);
    }

    @Override
    public void rollback(Savepoint savepoint) throws SQLException {
        connexionReelle.rollback(savepoint);
    }

    @Override
    public void releaseSavepoint(Savepoint savepoint) throws SQLException {
        connexionReelle.releaseSavepoint(savepoint);
    }

    @Override
    public Statement createStatement(int resultSetType, int resultSetConcurrency, int resultSetHoldability)
            throws SQLException {
        return connexionReelle.createStatement(resultSetType, resultSetConcurrency, resultSetHoldability);
    }

    @Override
    public PreparedStatement prepareStatement(String sql, int resultSetType, int resultSetConcurrency,
                                              int resultSetHoldability) throws SQLException {
        return connexionReelle.prepareStatement(sql, resultSetType, resultSetConcurrency, resultSetHoldability);
    }

    @Override
    public CallableStatement prepareCall(String sql, int resultSetType, int resultSetConcurrency,
                                         int resultSetHoldability) throws SQLException {
        return connexionReelle.prepareCall(sql, resultSetType, resultSetConcurrency, resultSetHoldability);
    }

    @Override
    public PreparedStatement prepareStatement(String sql, int autoGeneratedKeys) throws SQLException {
        return connexionReelle.prepareStatement(sql, autoGeneratedKeys);
    }

    @Override
    public PreparedStatement prepareStatement(String sql, int[] columnIndexes) throws SQLException {
        return connexionReelle.prepareStatement(sql, columnIndexes);
    }

    @Override
    public PreparedStatement prepareStatement(String sql, String[] columnNames) throws SQLException {
        return connexionReelle.prepareStatement(sql, columnNames);
    }

    @Override
    public Clob createClob() throws SQLException {
        return connexionReelle.createClob();
    }

    @Override
    public Blob createBlob() throws SQLException {
        return connexionReelle.createBlob();
    }

    @Override
    public NClob createNClob() throws SQLException {
        return connexionReelle.createNClob();
    }

    @Override
    public SQLXML createSQLXML() throws SQLException {
        return connexionReelle.createSQLXML();
    }

    @Override
    public boolean isValid(int timeout) throws SQLException {
        return connexionReelle.isValid(timeout);
    }

    @Override
    public void setClientInfo(String name, String value) throws SQLClientInfoException {
        connexionReelle.setClientInfo(name, value);
    }

    @Override
    public void setClientInfo(Properties properties) throws SQLClientInfoException {
        connexionReelle.setClientInfo(properties);
    }

    @Override
    public String getClientInfo(String name) throws SQLException {
        return connexionReelle.getClientInfo(name);
    }

    @Override
    public Properties getClientInfo() throws SQLException {
        return connexionReelle.getClientInfo();
    }

    @Override
    public Array createArrayOf(String typeName, Object[] elements) throws SQLException {
        return connexionReelle.createArrayOf(typeName, elements);
    }

    @Override
    public Struct createStruct(String typeName, Object[] attributes) throws SQLException {
        return connexionReelle.createStruct(typeName, attributes);
    }

    @Override
    public void setSchema(String schema) throws SQLException {
        connexionReelle.setSchema(schema);
    }

    @Override
    public String getSchema() throws SQLException {
        return connexionReelle.getSchema();
    }

    @Override
    public void abort(Executor executor) throws SQLException {
        connexionReelle.abort(executor);
    }

    @Override
    public void setNetworkTimeout(Executor executor, int milliseconds) throws SQLException {
        connexionReelle.setNetworkTimeout(executor, milliseconds);
    }

    @Override
    public int getNetworkTimeout() throws SQLException {
        return connexionReelle.getNetworkTimeout();
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        return connexionReelle.unwrap(iface);
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) throws SQLException {
        return connexionReelle.isWrapperFor(iface);
    }
}
