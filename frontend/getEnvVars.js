const getEnvVars = () => {
    let variables = {};
  
    if (process.env.REACT_APP_ENV === "production") {
      variables = ENV.prod;
    } else if (process.env.REACT_APP_ENV === "dev") {
      variables = ENV.dev;
    } else {
      variables = ENV.local;
    }
    return variables;
  };
  
  const ENV = {
    dev: {
      isms_BASE_URL: "https://dev.isms.nucleusteq.com/core/api/v1/isms",
      AUTH_TOKEN_URL: "https://dev.isms.nucleusteq.com/token/v1",
      AUTH_BASE_URL: "https://dev.isms.nucleusteq.com/auth/v1",
      isms_ADMIN_BASE_URL: "https://dev.isms.nucleusteq.com/core/api/v1/isms/admin",
      isms_EMPLOYEE_BASE_URL: "https://dev.isms.nucleusteq.com/api/v1/isms/employee",
      RESUME_BUILDER_BASE_URL: "https://resume.dev.isms.nucleusteq.com",
      isms_BASE_URL_2: "https://dev.isms.nucleusteq.com/api/v1/isms",
    },
    prod: {
       isms_BASE_URL_2: "https://isms.nucleusteq.com/api/v1/isms",
      isms_BASE_URL: "https://isms.nucleusteq.com/core/api/v1/isms",
      AUTH_TOKEN_URL: "https://isms.nucleusteq.com/token/v1",
      AUTH_BASE_URL: "https://isms.nucleusteq.com/auth/v1",
      isms_ADMIN_BASE_URL:
        "https://isms.nucleusteq.com/core/api/v1/isms/admin",
      isms_EMPLOYEE_BASE_URL: "https://isms.nucleusteq.com/api/v1/isms/employee",
      RESUME_BUILDER_BASE_URL: "https://resume.isms.nucleusteq.com",
    },
    local: {
      isms_BASE_URL: "http://localhost:8080/core/api/v1/isms",
      AUTH_TOKEN_URL: "http://localhost:9099/token/v1",
      AUTH_BASE_URL: "http://localhost:9098/auth/v1",
      isms_ADMIN_BASE_URL: "http://localhost:8082/core/api/v1/isms/admin",
      isms_EMPLOYEE_BASE_URL: "http://localhost:8086/api/v1/isms/employee",
      RESUME_BUILDER_BASE_URL: "https://resume.isms.nucleusteq.com",
    },
  };
  export default getEnvVars;
  